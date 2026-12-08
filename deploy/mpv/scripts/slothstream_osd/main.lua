-- SlothStream's on-screen controls. The TV app reads the controller and sends each press here:
--   script-message-to slothstream_osd press <CONFIRM|BACK|UP|DOWN|LEFT|RIGHT|NORTH|WEST>
-- States: hidden (video only), controls (title, timeline, buttons), tracks (Audio & subtitles panel),
-- up_next (a countdown to the next episode once the credits start).
local options = { next = false, background = "", raised = "", accent = "", text = "", muted = "" }
require("mp.options").read_options(options, "slothstream_osd")
require("draw").set_palette(options)

local render = require "render"
local thumbnails = require "thumbnails"
local tracks = require "tracks"

-- Exit code the TV app reads as "play the next episode".
local NEXT_EPISODE_EXIT = 4
local HIDE_AFTER_SECONDS = 5
-- Scrubbing moves a marker; the seek happens once the presses stop, so the preview has time to show.
local SCRUB_COMMIT_SECONDS = 1.5
local UP_NEXT_SECONDS = 10
-- Where the credits start when no chapter says: this long before the end.
local CREDITS_FALLBACK_SECONDS = 30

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
    up_next = nil, -- { remaining, total } while the countdown shows
    up_next_dismissed = false, -- Back on the card: the credits play out, and the card stays away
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
    if state.mode == "up_next" then
        overlay.data = render.up_next(state)
    elseif state.mode == "tracks" then
        overlay.data = render.tracks(state)
    else
        overlay.data = render.controls(state)
    end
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

local function play_next_episode()
    mp.commandv("quit", NEXT_EPISODE_EXIT)
end

local function run_button()
    local id = state.buttons[state.button].id
    if id == "pause" then
        mp.command("cycle pause")
    elseif id == "tracks" then
        open_tracks("audio")
    elseif id == "next" then
        play_next_episode()
    end
end

-- Seconds into the video where the credits start: the first chapter in the second half named like credits, or
-- CREDITS_FALLBACK_SECONDS before the end. Never later than leaves the countdown time to finish.
local credits_at = nil

local function find_credits_start()
    local duration = mp.get_property_number("duration", 0)
    if duration <= 0 then
        credits_at = nil
        return
    end
    local latest = duration - UP_NEXT_SECONDS - 2
    credits_at = math.max(0, math.min(latest, duration - CREDITS_FALLBACK_SECONDS))
    for _, chapter in ipairs(mp.get_property_native("chapter-list") or {}) do
        local title = (chapter.title or ""):lower()
        local named = title:find("credit") or title:find("ending") or title:find("outro")
            or title:find("%f[%w]ed%f[%W]")
        if named and chapter.time >= duration / 2 then
            credits_at = math.max(0, math.min(latest, chapter.time))
            return
        end
    end
end

mp.observe_property("duration", "number", find_credits_start)
mp.observe_property("chapter-list", "native", find_credits_start)

-- Counts down once a second; a paused video holds the count.
local countdown_timer = mp.add_periodic_timer(1, function()
    if not state.up_next or state.paused then
        return
    end
    state.up_next.remaining = state.up_next.remaining - 1
    if state.up_next.remaining <= 0 then
        play_next_episode()
        return
    end
    redraw()
end)
countdown_timer:kill()

local function show_up_next()
    state.up_next = { remaining = UP_NEXT_SECONDS, total = UP_NEXT_SECONDS }
    state.mode = "up_next"
    countdown_timer:kill()
    countdown_timer:resume()
end

local function close_up_next()
    state.up_next = nil
    countdown_timer:kill()
    if state.mode == "up_next" then
        state.mode = "hidden"
    end
end

-- Shows the card when playback reaches the credits with nothing else on screen, and takes it away (and forgets a
-- dismissal) when the viewer seeks back before them.
local function check_credits(position)
    if not options.next or not credits_at or not position then
        return
    end
    if position < credits_at then
        state.up_next_dismissed = false
        if state.up_next then
            close_up_next()
            redraw()
        end
        return
    end
    if state.mode == "hidden" and not state.up_next_dismissed then
        show_up_next()
        redraw()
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

-- Confirm plays the next episode now; Back stays for the credits; anything else stays too, and does what it does
-- with nothing on screen.
local UP_NEXT = {
    CONFIRM = play_next_episode,
    BACK = function()
        state.up_next_dismissed = true
        close_up_next()
    end,
}
for _, button in ipairs({ "UP", "DOWN", "LEFT", "RIGHT", "NORTH", "WEST" }) do
    UP_NEXT[button] = function()
        state.up_next_dismissed = true
        close_up_next()
        HIDDEN[button]()
    end
end

local HANDLERS = { hidden = HIDDEN, controls = CONTROLS, tracks = TRACKS, up_next = UP_NEXT }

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

-- Keeps the timeline moving while it shows, and watches for the credits.
mp.observe_property("time-pos", "number", function(_, position)
    check_credits(position)
    if state.mode == "controls" then
        redraw()
    end
end)
