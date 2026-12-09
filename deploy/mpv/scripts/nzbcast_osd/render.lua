-- Builds the overlay's ASS for each state; reads state, changes nothing.
local draw = require "draw"

local M = {}

local MARGIN = 120
local TIMELINE_Y = 900
local TIMELINE_WIDTH = 1920 - MARGIN * 2
local THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT = 384, 216

-- Measures text with libass through a hidden overlay, so buttons fit their labels.
local measure = mp.create_osd_overlay("ass-events")
measure.res_x, measure.res_y = 1920, 1080
measure.compute_bounds = true
measure.hidden = true
local widths = {}

local function text_width(text, size, bold)
    local key = string.format("%s|%d|%s", text, size, tostring(bold))
    if widths[key] then
        return widths[key]
    end
    measure.data = draw.text(0, 0, text, size, draw.colors.text, 7, bold)
    local bounds = measure:update()
    if not bounds or not bounds.x1 or bounds.x1 <= bounds.x0 then
        -- No screen to measure against yet; estimate, and measure again next time.
        return draw.text_width(text, size)
    end
    widths[key] = bounds.x1 - bounds.x0
    return widths[key]
end

-- The scrub preview's box on the 1920x1080 canvas, centred over [fraction] of the timeline but kept on screen.
function M.thumbnail_rect(fraction)
    local center = MARGIN + TIMELINE_WIDTH * fraction
    local x = math.max(MARGIN, math.min(1920 - MARGIN - THUMBNAIL_WIDTH, center - THUMBNAIL_WIDTH / 2))
    return x, TIMELINE_Y - 110 - THUMBNAIL_HEIGHT, THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT
end

local function clock(seconds)
    seconds = math.max(0, math.floor(seconds or 0))
    local hours, minutes, rest = math.floor(seconds / 3600), math.floor(seconds / 60) % 60, seconds % 60
    if hours > 0 then
        return string.format("%d:%02d:%02d", hours, minutes, rest)
    end
    return string.format("%d:%02d", minutes, rest)
end

-- The wall-clock time playback would finish from [position], as "9:42 PM"; the box's time zone decides the hour.
local function ends_at(position, duration)
    local speed = mp.get_property_number("speed", 1)
    local finish = os.time() + (duration - position) / speed
    return "Ends at " .. os.date("%I:%M %p", finish):gsub("^0", "")
end

local function pause_icon(x, y, paused, color)
    if paused then
        return draw.polygon({ x, y, x + 26, y + 16, x, y + 32 }, color)
    end
    return draw.box(x, y, 9, 32, color, "00", 2) .. "\n" .. draw.box(x + 17, y, 9, 32, color, "00", 2)
end

local function scrub_preview(events, scrub, fraction)
    local x, y, width, height = M.thumbnail_rect(fraction)
    -- A frame around the preview; also its placeholder until the frame arrives.
    table.insert(events, draw.box(x - 4, y - 4, width + 8, height + 8, draw.colors.accent, "00", 10))
    table.insert(events, draw.box(x, y, width, height, draw.colors.background, "00", 6))
    -- The time sits on a tab of its own, readable over any picture.
    local label = clock(scrub)
    local label_width = text_width(label, 34, true) + 32
    table.insert(events, draw.box(x + (width - label_width) / 2, y + height + 4, label_width, 48, draw.colors.accent, "00", 10))
    table.insert(events, draw.text(x + width / 2, y + height + 28, label, 34, draw.colors.background, 5, true))
end

local function timeline(events, focused, scrub)
    local position = scrub or mp.get_property_number("time-pos", 0)
    local duration = mp.get_property_number("duration", 0)
    local width = TIMELINE_WIDTH
    local fraction = duration > 0 and math.min(position / duration, 1) or 0
    local height = focused and 12 or 8
    local top = TIMELINE_Y - height / 2

    table.insert(events, draw.box(MARGIN, top, width, height, draw.colors.muted, "90", height / 2))
    table.insert(events, draw.box(MARGIN, top, width * fraction, height, draw.colors.accent, "00", height / 2))
    if focused then
        table.insert(events, draw.circle(MARGIN + width * fraction, TIMELINE_Y, 18, draw.colors.accent))
    end
    table.insert(events, draw.text(MARGIN, TIMELINE_Y - 34, clock(mp.get_property_number("time-pos", 0)), 34, draw.colors.text, 1))
    -- While scrubbing, the end time follows the marker: when it would end if playback jumped there.
    local remaining = clock(duration - position)
    table.insert(events, draw.text(1920 - MARGIN, TIMELINE_Y - 34, ends_at(position, duration), 34, draw.colors.text, 3, true))
    table.insert(events, draw.text(1920 - MARGIN, TIMELINE_Y - 76, remaining .. " left", 28, draw.colors.muted, 3))
    if scrub then
        scrub_preview(events, scrub, fraction)
    end
end

local function buttons(events, state)
    local x = MARGIN
    for index, button in ipairs(state.buttons) do
        local focused = state.focus == "buttons" and state.button == index
        local has_icon = button.id == "pause"
        local width = text_width(button.label, 32, true) + 64 + (has_icon and 44 or 0)
        local fill, ink = draw.colors.raised, draw.colors.text
        if focused then
            fill, ink = draw.colors.accent, draw.colors.background
        end
        table.insert(events, draw.box(x, 950, width, 72, fill, focused and "00" or "30", 16))
        local text_x = x + 32
        if has_icon then
            table.insert(events, pause_icon(x + 30, 970, state.paused, ink))
            text_x = text_x + 44
        end
        table.insert(events, draw.text(text_x, 986, button.label, 32, ink, 4, true))
        x = x + width + 24
    end
end

function M.controls(state)
    local events = {}
    -- Scrims keep the title and controls readable over a bright picture.
    table.insert(events, draw.box(0, 0, 1920, 170, draw.colors.background, "50"))
    table.insert(events, draw.box(0, 780, 1920, 300, draw.colors.background, "40"))
    table.insert(events, draw.text(MARGIN, 64, mp.get_property("media-title", ""), 44, draw.colors.text, 7, true))
    timeline(events, state.focus == "timeline", state.scrub)
    buttons(events, state)
    return table.concat(events, "\n")
end

-- The Up next card in the bottom right: a focused button counting down, a bar draining with it, and how to stay.
function M.up_next(state)
    local events = {}
    local label = string.format("Next episode in %d", math.max(0, math.ceil(state.up_next.remaining)))
    local hint = "Back to keep watching"
    local button_width = text_width("Next episode in 10", 32, true) + 64
    local card_width = math.max(button_width, text_width(hint, 26)) + 64
    local card_x, card_y = 1920 - MARGIN - card_width, 1080 - 96 - 196
    local button_x = card_x + 32
    table.insert(events, draw.box(card_x, card_y, card_width, 196, draw.colors.background, "20", 20))
    table.insert(events, draw.box(button_x, card_y + 32, card_width - 64, 72, draw.colors.accent, "00", 16))
    table.insert(events, draw.text(button_x + 32, card_y + 68, label, 32, draw.colors.background, 4, true))
    local fraction = math.max(0, math.min(1, state.up_next.remaining / state.up_next.total))
    table.insert(events, draw.box(button_x, card_y + 116, card_width - 64, 6, draw.colors.muted, "90", 3))
    table.insert(events, draw.box(button_x, card_y + 116, (card_width - 64) * fraction, 6, draw.colors.accent, "00", 3))
    table.insert(events, draw.text(button_x, card_y + 150, hint, 26, draw.colors.muted, 4))
    return table.concat(events, "\n")
end

local PANEL_X = 1100
local ROW_HEIGHT = 68
local VISIBLE_ROWS = 11

local function column(events, x, heading, entries, focused_row)
    table.insert(events, draw.text(x, 150, heading, 36, draw.colors.muted, 7, true))
    local first = math.max(1, (focused_row or 1) - VISIBLE_ROWS + 1)
    for index = first, math.min(#entries, first + VISIBLE_ROWS - 1) do
        local entry = entries[index]
        local y = 220 + (index - first) * ROW_HEIGHT
        local ink = draw.colors.text
        if index == focused_row then
            table.insert(events, draw.box(x - 24, y, 340, ROW_HEIGHT - 8, draw.colors.accent, "00", 12))
            ink = draw.colors.background
        end
        if entry.selected then
            table.insert(events, draw.polygon(
                { x - 4, y + 32, x + 4, y + 24, x + 12, y + 32, x + 28, y + 14, x + 36, y + 22, x + 12, y + 46 },
                ink
            ))
        end
        table.insert(events, draw.text(x + 48, y + 30, entry.label, 32, ink, 4, entry.selected))
    end
end

function M.tracks(state)
    local events = {}
    table.insert(events, draw.box(PANEL_X, 0, 1920 - PANEL_X, 1080, draw.colors.background, "10"))
    table.insert(events, draw.text(PANEL_X + 64, 64, "Audio & subtitles", 44, draw.colors.text, 7, true))
    column(events, PANEL_X + 88, "Audio", state.tracks.audio, state.column == "audio" and state.row or nil)
    column(events, PANEL_X + 448, "Subtitles", state.tracks.sub, state.column == "sub" and state.row or nil)
    return table.concat(events, "\n")
end

return M
