-- Preview frames for the scrub position. Opening a stream costs ~4 s (the release's header and index come over
-- Usenet), so a second, hidden mpv opens it once and then only seeks (~0.5 s each), writing one small raw frame per
-- seek. The main mpv shows that frame as a bitmap overlay above the controls.
local utils = require "mp.utils"

local M = {}

local OVERLAY_ID = 7
local DIRECTORY = os.getenv("XDG_RUNTIME_DIR") or "/tmp"
local FILE = DIRECTORY .. "/slothstream-preview.bgra"
local SOCKET = DIRECTORY .. "/slothstream-preview.sock"
-- The frame on screen, copied from FILE: FILE is deleted before each seek, and the overlay is re-added from this
-- copy whenever the marker moves.
local SHOWN = DIRECTORY .. "/slothstream-preview-shown.bgra"
local POLL_SECONDS = 0.05
local GIVE_UP_SECONDS = 10

-- mpv's Lua has no sockets; python3 (always on Ubuntu) sends the helper its one IPC line.
local SEND = "import socket, sys; s = socket.socket(socket.AF_UNIX); s.connect(sys.argv[1]); s.send(sys.argv[2].encode())"

local helper = nil -- the running helper's async command
local width, height = 0, 0
local wanted = nil -- { seconds, on_ready, since }: the newest request
local in_flight = nil -- seconds of the seek the helper is working on
local poller = nil
local has_frame = false

local function frame_ready()
    local info = utils.file_info(FILE)
    return info and info.size == width * height * 4
end

local function send_seek(seconds)
    os.remove(FILE)
    in_flight = seconds
    mp.command_native_async({
        name = "subprocess",
        playback_only = false,
        args = { "python3", "-c", SEND, SOCKET, string.format('{"command":["seek",%f,"absolute+keyframes"]}\n', seconds) },
    }, function() end)
end

local function stop_polling()
    wanted = nil
    in_flight = nil
    poller:kill()
end

-- A seek in flight is never cancelled: while the marker keeps moving, each frame that lands is shown and the
-- helper moves on to the newest position, so holding a direction still shows frames along the way.
local function poll()
    if not wanted then
        return
    end
    if in_flight and frame_ready() then
        local source, copy = io.open(FILE, "rb"), io.open(SHOWN, "wb")
        copy:write(source:read("*a"))
        source:close()
        copy:close()
        has_frame = true
        mp.msg.debug(string.format("Preview frame for %.0f s", in_flight))
        local done = in_flight
        in_flight = nil
        wanted.on_ready()
        if wanted and wanted.seconds == done then
            stop_polling()
            return
        end
    end
    -- The helper is still opening the stream until its socket appears.
    if wanted and not in_flight and utils.file_info(SOCKET) then
        send_seek(wanted.seconds)
    end
    if wanted and mp.get_time() - wanted.since > GIVE_UP_SECONDS then
        mp.msg.warn("No preview frame after " .. GIVE_UP_SECONDS .. " s")
        stop_polling()
    end
end

-- Starts the helper on the playing stream at [pixel_width] x [pixel_height], if it is not running already.
function M.prepare(pixel_width, pixel_height)
    if helper then
        return
    end
    width, height = pixel_width, pixel_height
    os.remove(SOCKET)
    helper = mp.command_native_async({
        name = "subprocess",
        playback_only = true,
        args = {
            "mpv", "--no-config", "--really-quiet", "--no-terminal", "--idle", "--pause", "--keep-open=always",
            "--input-ipc-server=" .. SOCKET,
            "--start=" .. mp.get_property_number("time-pos", 0),
            "--vid=1", "--no-sub", "--no-audio", "--hr-seek=no",
            "--demuxer-readahead-secs=0", "--demuxer-max-bytes=512KiB",
            "--vd-lavc-skiploopfilter=all", "--vd-lavc-fast", "--hwdec=no",
            string.format("--vf=scale=%d:%d:force_original_aspect_ratio=decrease,pad=%d:%d:(ow-iw)/2:(oh-ih)/2,format=bgra",
                width, height, width, height),
            "--sws-scaler=fast-bilinear",
            "--ovc=rawvideo", "--of=image2", "--ofopts=update=1", "--o=" .. FILE,
            mp.get_property("path"),
        },
    }, function()
        helper = nil
    end)
end

-- Asks for the frame at [seconds]; [on_ready] runs once it is on disk. A newer request replaces an older one.
function M.request(seconds, on_ready)
    if not helper then
        return
    end
    wanted = { seconds = seconds, on_ready = on_ready, since = mp.get_time() }
    if not poller then
        poller = mp.add_periodic_timer(POLL_SECONDS, poll)
    end
    poller:resume()
end

-- Shows the latest frame at OSD pixel position [x], [y]; also moves it there while the next one is on its way.
function M.show(x, y)
    if not has_frame then
        return
    end
    mp.msg.debug(string.format("Preview at %d, %d", x, y))
    mp.commandv("overlay-add", OVERLAY_ID, math.floor(x), math.floor(y), SHOWN, 0, "bgra", width, height, width * 4)
end

-- Clears the frame too, so the next scrub does not open on this one's picture.
function M.hide()
    wanted = nil
    in_flight = nil
    has_frame = false
    mp.commandv("overlay-remove", OVERLAY_ID)
end

mp.register_event("shutdown", function()
    if helper then
        mp.abort_async_command(helper)
    end
    os.remove(FILE)
    os.remove(SHOWN)
    os.remove(SOCKET)
end)

return M
