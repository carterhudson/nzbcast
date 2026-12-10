#!/bin/sh
# Restarts wayvnc when the TV's mode changes (it wakes from standby at a different size), so the remote view never
# serves a stale frame size. Sway also sends output events when wayvnc starts capturing, so only a changed mode
# counts: restarting on every event would drop each new viewer.
modes() { swaymsg -t get_outputs | grep -A3 '"current_mode"'; }
last=$(modes)
swaymsg -m -t subscribe '["output"]' | while read -r _; do
    sleep 2
    now=$(modes)
    [ "$now" = "$last" ] && continue
    last=$now
    systemctl --user restart wayvnc
done
