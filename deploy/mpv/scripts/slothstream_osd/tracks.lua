-- The audio and subtitle choices for the panel, read from mpv's track-list.
local languages = require "languages"

local M = {}

local CHANNELS = { [1] = "Mono", [2] = "Stereo", [6] = "5.1", [8] = "7.1" }

local function label(track)
    local parts = { languages.name(track.lang) }
    if track.type == "audio" and track["demux-channel-count"] then
        local count = track["demux-channel-count"]
        table.insert(parts, CHANNELS[count] or (count .. " ch"))
    end
    if track["hearing-impaired"] then
        table.insert(parts, "(SDH)")
    end
    if track.forced then
        table.insert(parts, "(Forced)")
    end
    -- Commentary tracks share their language with the main one; their title tells them apart.
    if track.title and track.title:lower():find("comment") then
        table.insert(parts, "(Commentary)")
    end
    return table.concat(parts, " ")
end

-- { audio = { {id, label, selected}, ... }, sub = { Off, ... } }
function M.list()
    local result = {
        audio = {},
        sub = { { id = "no", label = "Off", selected = true } },
    }
    for _, track in ipairs(mp.get_property_native("track-list") or {}) do
        local entries = result[track.type]
        if entries then
            table.insert(entries, { id = track.id, label = label(track), selected = track.selected })
            if track.type == "sub" and track.selected then
                result.sub[1].selected = false
            end
        end
    end
    return result
end

function M.choose(kind, entry)
    mp.set_property(kind == "audio" and "aid" or "sid", tostring(entry.id))
end

return M
