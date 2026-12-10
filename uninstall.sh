#!/bin/bash
# Removes what install.sh set up, in either mode, as root:
#   curl -fsSL https://github.com/carterhudson/nzbcast/releases/latest/download/uninstall.sh | sudo bash
# Settings (with the keys and passwords), watch progress and My List stay unless --purge is given:
#   curl -fsSL .../uninstall.sh | sudo bash -s -- --purge
# Packages, the user kiosk and the host name stay: other software may use them.
set -euo pipefail

KIOSK_HOME=/home/kiosk

# Runs after bash has read the whole script, as install.sh does.
main() {
    [ "$(id -u)" -eq 0 ] || { echo "Run as root: curl ... | sudo bash" >&2; exit 1; }
    command -v systemctl >/dev/null || { echo "Nothing to remove: install.sh runs only on Linux with systemd." >&2; exit 1; }
    local purge=false
    [ "${1:-}" != "--purge" ] || purge=true

    # Settings alone count too, so --purge still clears them after an earlier uninstall.
    if [ -d "$KIOSK_HOME/nzbcast" ] || [ -d "$KIOSK_HOME/.config/nzbcast" ]; then remove_kiosk; fi
    if [ -d /opt/nzbcast ] || [ -d /etc/nzbcast ]; then remove_server_only; fi

    step "Removing the browser address"
    systemctl disable --now nzbcast-port80.service 2>/dev/null || true
    rm -f /etc/systemd/system/nzbcast-port80.service
    systemctl daemon-reload
    if command -v ufw >/dev/null && ufw status | grep -q "Status: active"; then
        ufw delete allow 8700/tcp || true
        ufw delete allow 5353/udp || true
    fi

    step "Done"
    echo "Left in place: the packages install.sh added, the user kiosk if there was one, and the host name"
    echo "$(hostname). Remove Moonlight with: flatpak uninstall com.moonlight_stream.Moonlight"
}

remove_kiosk() {
    step "Removing the TV kiosk"
    systemctl disable --now kiosk@tty1.service 2>/dev/null || true
    systemctl enable --now getty@tty1.service 2>/dev/null || true
    rm -f /etc/systemd/system/kiosk@.service /etc/pam.d/kiosk
    kiosk_systemctl disable --now nzbcast-server wayvnc 2>/dev/null || true
    rm -f "$KIOSK_HOME/.config/systemd/user/nzbcast-server.service" "$KIOSK_HOME/.config/systemd/user/wayvnc.service"
    kiosk_systemctl daemon-reload 2>/dev/null || true
    loginctl disable-linger kiosk
    rm -rf "$KIOSK_HOME/nzbcast" "$KIOSK_HOME/.config/sway" "$KIOSK_HOME/.config/mpv" \
        "$KIOSK_HOME/.config/wireplumber/wireplumber.conf.d/51-no-controller-audio.conf"
    if $purge; then
        rm -rf "$KIOSK_HOME/.config/nzbcast" "$KIOSK_HOME/.local/share/nzbcast"
        echo "Removed settings, watch progress and My List."
    else
        echo "Kept settings in $KIOSK_HOME/.config/nzbcast and the library in $KIOSK_HOME/.local/share/nzbcast."
    fi
}

remove_server_only() {
    step "Removing the server"
    systemctl disable --now nzbcast.service 2>/dev/null || true
    rm -f /etc/systemd/system/nzbcast.service
    rm -rf /opt/nzbcast
    if $purge; then
        rm -rf /etc/nzbcast /var/lib/nzbcast
        userdel nzbcast 2>/dev/null || true
        echo "Removed settings, watch progress and My List."
    else
        echo "Kept settings in /etc/nzbcast and the library in /var/lib/nzbcast (and their owner, user nzbcast)."
    fi
}

kiosk_systemctl() { systemctl --user --machine=kiosk@.host "$@"; }

step() { printf '\n== %s\n' "$1"; }

main "$@"
