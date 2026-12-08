-- ASS drawing helpers on a fixed 1920x1080 canvas (the overlay scales it to the screen).
local M = {}

-- The TV app's palette, as ASS colours (BBGGRR). Canopy until set_palette passes the viewer's choice.
M.colors = {
    background = "252E1F",
    raised = "313B2B",
    accent = "5EB4E0",
    text = "DDEBF2",
    muted = "A0B5A9",
}

-- Takes the app's colours as RRGGBB (script options) and keeps them as ASS's BBGGRR.
function M.set_palette(colors)
    for _, role in ipairs({ "background", "raised", "accent", "text", "muted" }) do
        local rgb = colors[role]
        if rgb and #rgb == 6 then M.colors[role] = rgb:sub(5, 6) .. rgb:sub(3, 4) .. rgb:sub(1, 2) end
    end
end

local FONT = "Atkinson Hyperlegible"

-- Text as ASS shows it literally: braces and backslashes would otherwise be read as tags.
function M.escape(text)
    text = text:gsub("\\", "\\\239\187\191")
    text = text:gsub("{", "\\{")
    text = text:gsub("}", "\\}")
    return (text:gsub("\n", "\\N"))
end

-- A filled rectangle with corners of [radius]; alpha is ASS hex, 00 opaque to FF clear.
function M.box(x, y, width, height, color, alpha, radius)
    local r = math.min(radius or 0, width / 2, height / 2)
    local c = r * 0.4477 -- bezier control offset for a quarter circle
    local right, bottom = x + width, y + height
    local path = string.format(
        "m %.1f %.1f l %.1f %.1f b %.1f %.1f %.1f %.1f %.1f %.1f l %.1f %.1f b %.1f %.1f %.1f %.1f %.1f %.1f "
            .. "l %.1f %.1f b %.1f %.1f %.1f %.1f %.1f %.1f l %.1f %.1f b %.1f %.1f %.1f %.1f %.1f %.1f",
        x + r, y, right - r, y,
        right - c, y, right, y + c, right, y + r,
        right, bottom - r,
        right, bottom - c, right - c, bottom, right - r, bottom,
        x + r, bottom,
        x + c, bottom, x, bottom - c, x, bottom - r,
        x, y + r,
        x, y + c, x + c, y, x + r, y
    )
    return string.format("{\\an7\\pos(0,0)\\bord0\\shad0\\1c&H%s&\\1a&H%s&\\p1}%s{\\p0}", color, alpha or "00", path)
end

function M.circle(centerX, centerY, radius, color)
    return M.box(centerX - radius, centerY - radius, radius * 2, radius * 2, color, "00", radius)
end

-- Any closed shape from points {x1, y1, x2, y2, ...}.
function M.polygon(points, color)
    local path = string.format("m %.1f %.1f", points[1], points[2])
    for i = 3, #points, 2 do
        path = path .. string.format(" l %.1f %.1f", points[i], points[i + 1])
    end
    return string.format("{\\an7\\pos(0,0)\\bord0\\shad0\\1c&H%s&\\1a&H00&\\p1}%s{\\p0}", color, path)
end

-- Text anchored by [align] (numpad layout: 7 top left, 4 middle left, 5 centre).
function M.text(x, y, text, size, color, align, bold)
    return string.format(
        "{\\an%d\\pos(%d,%d)\\fn%s\\fs%d\\b%d\\bord0\\shad0\\1c&H%s&\\1a&H00&}%s",
        align or 7, x, y, FONT, size, bold and 1 or 0, color, M.escape(text)
    )
end

-- Width of [text] at [size], estimated from the font's average glyph; for when libass cannot measure (no screen).
function M.text_width(text, size)
    return #text * size * 0.47
end

return M
