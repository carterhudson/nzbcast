-- SlothStream's on-screen controls. The TV app reads the controller and sends each press here:
--   script-message-to slothstream_osd press <CONFIRM|BACK|UP|DOWN|LEFT|RIGHT|NORTH|WEST>
-- States: hidden (video only), controls (title, timeline, buttons), tracks (Audio & subtitles panel).
local options = { next = false }
require("mp.options").read_options(options, "slothstream_osd")

local render = require "render"
local thumbnails = require "thumbnails"
local tracks = require "tracks"

-- Exit code the TV app reads as "play the next episode".
local NEXT_EPISODE_EXIT = 4
local HIDE_AFTER_SECONDS = 5
-- Scrubbing moves a marker; the seek happens once the presses stop, so the preview has time to show.
local SCRUB_COMMIT_SECONDS = 1.5

local overlay = mp.create_osd_overlay("ass-events")
overlay.res_x, overlay.res_y = 1920, 1080

local state = {
    mode = "hidden",
    focus = "timeline", -- in controls: timeline or buttons
    button = 1,
    column = "audio", -- in tracks: audio or sub
    row = 1,
    paused = false,
    scrub = nil, -- seconds the marker is at while scrubbing
    buttons = {},
    tracks = nil,
}

local function update_buttons()
    state.buttons = {
        { id = "pause", label = state.paused and "Play" or "Pause" },
        { id = "tracks", label = "Audio & subtitles" },
    }
    if options.next then
        table.insert(state.buttons, { id = "next", label = "Next episode" })
    end
end

local function redraw()
    if state.mode == "hidden" then
        overlay:remove()
        return
    end
    update_buttons()
    overlay.data = state.mode == "tracks" and render.tracks(state) or render.controls(state)
    overlay:update()
end

local hide_timer = mp.add_timeout(HIDE_AFTER_SECONDS, function()
    -- Paused, the controls stay up so the timeline is there to read.
    if state.mode == "controls" and not state.paused and not state.scrub then
        state.mode = "hidden"
        redraw()
    end
end)
hide_timer:kill()

local function end_scrub()
    state.scrub = nil
    thumbnails.hide()
end

local function commit_scrub()
    if not state.scrub then
        return
    end
    mp.commandv("seek", state.scrub, "absolute")
    end_scrub()
    redraw()
end

local commit_timer = mp.add_timeout(SCRUB_COMMIT_SECONDS, commit_scrub)
commit_timer:kill()

-- The preview's size in OSD pixels; headless renders have no OSD size, and are 1920 wide.
local function preview_scale()
    local osd = mp.get_property_native("osd-dimensions")
    return ((osd and osd.w > 0) and osd.w or 1920) / 1920
end

-- Puts the preview over the marker, and asks for the frame there. Every press asks: the helper answers in
-- ~0.5 s, and a newer request replaces an older one, so holding a direction still shows frames along the way.
local function update_thumbnail()
    local duration = mp.get_property_number("duration", 0)
    if not state.scrub or duration <= 0 then
        return
    end
    local function place()
        if state.scrub then
            local x, y = render.thumbnail_rect(state.scrub / duration)
            local scale = preview_scale()
            thumbnails.show(x * scale, y * scale)
        end
    end
    place()
    thumbnails.request(state.scrub, place)
end

local function show_controls(focus)
    -- Opens the stream for previews now, so they are quick by the time the viewer scrubs.
    local _, _, width, height = render.thumbnail_rect(0)
    local scale = preview_scale()
    thumbnails.prepare(math.floor(width * scale), math.floor(height * scale))
    state.mode = "controls"
    state.focus = focus or state.focus
    hide_timer:kill()
    hide_timer:resume()
end

local function focused_row_entries()
    return state.tracks[state.column]
end

local function open_tracks(column)
    commit_scrub()
    state.tracks = tracks.list()
    state.mode = "tracks"
    state.column = column or "audio"
    state.row = 1
    for index, entry in ipairs(focused_row_entries()) do
        if entry.selected then
            state.row = index
        end
    end
end

local function seek(seconds)
    local duration = mp.get_property_number("duration", 0)
    local from = state.scrub or mp.get_property_number("time-pos", 0)
    state.scrub = math.max(0, math.min(duration, from + seconds))
    commit_timer:kill()
    commit_timer:resume()
end

local function run_button()
    local id = state.buttons[state.button].id
    if id == "pause" then
        mp.command("cycle pause")
    elseif id == "tracks" then
        open_tracks("audio")
    elseif id == "next" then
        mp.commandv("quit", NEXT_EPISODE_EXIT)
    end
end

local HIDDEN = {
    CONFIRM = function()
        mp.command("cycle pause")
        show_controls("timeline")
    end,
    LEFT = function()
        seek(-10)
        show_controls("timeline")
    end,
    RIGHT = function()
        seek(30)
        show_controls("timeline")
    end,
    UP = function() show_controls("timeline") end,
    DOWN = function() show_controls("buttons") end,
    NORTH = function() open_tracks("sub") end,
    WEST = function() open_tracks("audio") end,
    BACK = function() mp.command("quit") end,
}

local CONTROLS = {
    CONFIRM = function()
        if state.scrub then
            commit_scrub()
        elseif state.focus == "timeline" then
            mp.command("cycle pause")
        else
            run_button()
        end
    end,
    LEFT = function()
        if state.focus == "timeline" then
            seek(-10)
        else
            state.button = math.max(1, state.button - 1)
        end
    end,
    RIGHT = function()
        if state.focus == "timeline" then
            seek(30)
        else
            state.button = math.min(#state.buttons, state.button + 1)
        end
    end,
    UP = function() state.focus = "timeline" end,
    DOWN = function()
        commit_scrub()
        state.focus = "buttons"
    end,
    NORTH = function() open_tracks("sub") end,
    WEST = function() open_tracks("audio") end,
    BACK = function()
        -- Backs out of a scrub first, leaving playback where it was.
        if state.scrub then
            commit_timer:kill()
            end_scrub()
        else
            state.mode = "hidden"
        end
    end,
}

local TRACKS = {
    CONFIRM = function()
        local entry = focused_row_entries()[state.row]
        if not entry then
            return
        end
        tracks.choose(state.column, entry)
        -- Shows the new tick; the choice applies at once and the panel stays for the other column.
        state.tracks = tracks.list()
    end,
    LEFT = function()
        state.column = "audio"
        state.row = math.min(state.row, #focused_row_entries())
    end,
    RIGHT = function()
        state.column = "sub"
        state.row = math.min(state.row, #focused_row_entries())
    end,
    UP = function() state.row = math.max(1, state.row - 1) end,
    DOWN = function() state.row = math.min(#focused_row_entries(), state.row + 1) end,
    NORTH = function() show_controls("buttons") end,
    WEST = function() show_controls("buttons") end,
    BACK = function() show_controls("buttons") end,
}

local HANDLERS = { hidden = HIDDEN, controls = CONTROLS, tracks = TRACKS }

mp.register_script_message("press", function(button)
    local handler = HANDLERS[state.mode][button]
    if not handler then
        return
    end
    handler()
    if state.scrub then
        update_thumbnail()
    end
    if state.mode == "controls" then
        -- Any press keeps the controls up a while longer.
        hide_timer:kill()
        hide_timer:resume()
    end
    redraw()
end)

mp.observe_property("pause", "bool", function(_, paused)
    state.paused = paused or false
    if state.mode == "controls" and not state.paused then
        hide_timer:kill()
        hide_timer:resume()
    end
    redraw()
end)

-- For renders without a screen: writes the overlay as it stands to <dir>/<name>.ass.
mp.register_script_message("dump", function(directory, name)
    local file = io.open(directory .. "/" .. name .. ".ass", "w")
    file:write(state.mode == "hidden" and "" or overlay.data)
    file:close()
end)

-- Paused, time-pos stands still but the clock does not: keeps "Ends at" true.
mp.add_periodic_timer(10, function()
    if state.mode == "controls" and state.paused then
        redraw()
    end
end)

-- Keeps the timeline moving while it shows.
mp.observe_property("time-pos", "number", function()
    if state.mode == "controls" then
        redraw()
    end
end)
