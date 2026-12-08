-- Presses buttons on a timer and dumps the overlay after each step; used by render.sh, not installed.
local out = mp.get_opt("render-out")
local steps = {
    { "scrub", "LEFT", "LEFT" },
    { "scrub-preview" },
    { "controls", "BACK", "CONFIRM" },
    { "controls-buttons", "DOWN" },
    { "controls-next", "RIGHT" },
    { "tracks-audio", "CONFIRM" },
    { "tracks-subtitles", "RIGHT", "DOWN" },
    -- Back out to the video, then jump into the credits (the last 30 s of the 120 s clip).
    { "credits", "BACK", "BACK", seek = 100 },
    { "up-next" },
}
local index = 0
mp.add_periodic_timer(0.6, function()
    index = index + 1
    local step = steps[index]
    if not step then
        mp.command("quit")
        return
    end
    for i = 2, #step do
        mp.commandv("script-message-to", "slothstream_osd", "press", step[i])
    end
    if step.seek then
        mp.commandv("seek", step.seek, "absolute")
    end
    mp.add_timeout(0.2, function()
        mp.commandv("script-message-to", "slothstream_osd", "dump", out, step[1])
        -- The preview frame is deleted when mpv quits; keep a copy for the composite.
        local preview = io.open((os.getenv("XDG_RUNTIME_DIR") or "/tmp") .. "/slothstream-preview.bgra", "rb")
        if preview then
            local copy = io.open(out .. "/" .. step[1] .. ".bgra", "wb")
            copy:write(preview:read("*a"))
            copy:close()
            preview:close()
        end
    end)
end)
