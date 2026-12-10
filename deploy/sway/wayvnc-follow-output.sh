#!/bin/sh
# wayvnc exits when the TV goes to standby and its output disappears, and a restart that catches the output half
# restored serves a broken frame size. Restart it again on every output change, once the output has settled.
swaymsg -m -t subscribe '["output"]' | while read -r _; do
    sleep 2
    systemctl --user restart wayvnc
done
