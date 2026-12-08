-- Presses buttons on a timer and dumps the overlay after each step; used by render.sh, not installed.
local out = mp.get_opt("render-out")
local steps = {
    { "controls", "CONFIRM" },
    { "controls-buttons", "DOWN" },
    { "controls-next", "RIGHT" },
    { "tracks-audio", "CONFIRM" },
    { "tracks-subtitles", "RIGHT", "DOWN" },
}
local index = 0
mp.add_periodic_timer(0.5, function()
    index = index + 1
    local step = steps[index]
    if not step then
        mp.command("quit")
        return
    end
    for i = 2, #step do
        mp.commandv("script-message-to", "slothstream_osd", "press", step[i])
    end
    mp.add_timeout(0.2, function()
        mp.commandv("script-message-to", "slothstream_osd", "dump", out, step[1])
    end)
end)
