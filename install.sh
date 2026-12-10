#!/bin/bash
# Installs NzbCast on an Ubuntu machine, or updates it to the latest release. Run as root:
#   curl -fsSL https://github.com/carterhudson/nzbcast/releases/latest/download/install.sh | sudo bash
# It asks whether to make the machine a TV box (the kiosk: a fullscreen TV app on the screen, driven by a controller,
# with Moonlight for games) or to run only the server, watched in a browser at http://nzbcast.local. To answer ahead:
#   curl ... | sudo bash -s -- --kiosk          or          curl ... | sudo bash -s -- --server-only
# An update keeps the mode it was installed with. Settings, watch progress and My List are kept.
# Environment:
#   NZBCAST_VERSION    a release tag such as v0.2.0; the latest release when unset
#   NZBCAST_HOSTNAME   renames the machine on the home network; a first install names it nzbcast
#   NZBCAST_DOWNLOAD   where the release archives are; overrides NZBCAST_VERSION (for testing a build)
set -euo pipefail

REPO=https://github.com/carterhudson/nzbcast
KIOSK_HOME=/home/kiosk
SERVER_HOME=/opt/nzbcast

# Everything runs from main, after bash has read the whole script: under `curl | bash`, commands that read standard
# input (apt-get, flatpak) would otherwise swallow the rest of it.
main() {
    [ "$(id -u)" -eq 0 ] || fail "Run as root: curl ... | sudo bash"
    command -v apt-get >/dev/null && command -v systemctl >/dev/null || fail "This installer needs Ubuntu or another apt-based Linux with systemd."
    export DEBIAN_FRONTEND=noninteractive

    local installed=""
    [ ! -d "$KIOSK_HOME/nzbcast/server" ] || installed=kiosk
    [ ! -d "$SERVER_HOME/server" ] || installed=server-only
    local mode=""
    case "${1:-}" in
        --kiosk) mode=kiosk ;;
        --server-only) mode=server-only ;;
        "") mode=$installed ;;
        *) fail "Unknown option $1; use --kiosk or --server-only." ;;
    esac
    [ -n "$mode" ] || mode=$(ask_mode)
    if [ -n "$installed" ] && [ "$mode" != "$installed" ]; then
        fail "This machine has the $installed install. Run uninstall.sh first to switch to $mode."
    fi

    local download=$REPO/releases/latest/download
    [ -z "${NZBCAST_VERSION:-}" ] || download=$REPO/releases/download/$NZBCAST_VERSION
    download=${NZBCAST_DOWNLOAD:-$download}
    WORK=$(mktemp -d)
    trap 'rm -rf "$WORK"' EXIT

    step "Installing packages"
    apt-get update -q
    apt-get install -y -q curl ffmpeg avahi-daemon nftables
    # Intel's VAAPI driver, for converting video on the GPU; only built for x86.
    if [ "$(dpkg --print-architecture)" = amd64 ]; then apt-get install -y -q intel-media-va-driver; fi
    if [ "$mode" = kiosk ]; then
        apt-get install -y -q openjdk-21-jre sway xwayland bluez flatpak pipewire pipewire-pulse pipewire-alsa \
            wireplumber mpv wayvnc
        flatpak remote-add --if-not-exists flathub https://dl.flathub.org/repo/flathub.flatpakrepo
        flatpak install -y --noninteractive flathub com.moonlight_stream.Moonlight
    else
        apt-get install -y -q openjdk-21-jre-headless
    fi

    step "Downloading NzbCast from $download"
    local parts="server deploy"
    [ "$mode" != kiosk ] || parts="$parts tv"
    for part in $parts; do
        curl -fsSL "$download/nzbcast-$part.tar.gz" | tar xz -C "$WORK"
    done

    if [ "$mode" = kiosk ]; then install_kiosk; else install_server_only; fi

    step "Making the browser app reachable"
    if [ -z "$installed" ] || [ -n "${NZBCAST_HOSTNAME:-}" ]; then
        local name=${NZBCAST_HOSTNAME:-nzbcast}
        # Not fatal: the server works by address too, and some containers fix the host name.
        if hostnamectl set-hostname "$name"; then
            if grep -q '^127\.0\.1\.1' /etc/hosts; then
                sed -i "s/^127\.0\.1\.1.*/127.0.1.1 $name/" /etc/hosts
            else
                echo "127.0.1.1 $name" >> /etc/hosts
            fi
        else
            echo "Could not rename this machine; it keeps the name $(hostname)."
        fi
    fi
    systemctl enable avahi-daemon
    systemctl restart avahi-daemon
    install -m 644 "$WORK/deploy/nzbcast-port80.service" /etc/systemd/system/
    systemctl daemon-reload
    systemctl enable nzbcast-port80
    systemctl restart nzbcast-port80
    if command -v ufw >/dev/null && ufw status | grep -q "Status: active"; then
        ufw allow 8700/tcp
        ufw allow 5353/udp
    fi

    step "Done"
    echo "Open http://$(hostname).local/settings from a phone or computer on your network to finish setting up."
}

# The TV box: user kiosk runs sway on tty1 with the TV app, and the server as a user service.
install_kiosk() {
    step "Setting up user kiosk"
    id kiosk >/dev/null 2>&1 || useradd --create-home --shell /bin/bash kiosk
    join_groups kiosk video render input audio bluetooth
    loginctl enable-linger kiosk
    # Lingering starts the user's systemd in the background; the user services below need it running.
    systemctl start "user@$(id -u kiosk).service"
    systemctl enable --now bluetooth

    step "Installing the apps"
    local config=$KIOSK_HOME/.config
    sudo -u kiosk mkdir -p "$KIOSK_HOME/nzbcast" "$config/mpv" "$config/sway" "$config/wireplumber" \
        "$config/systemd/user" "$config/nzbcast"
    rm -rf "$KIOSK_HOME/nzbcast/server" "$KIOSK_HOME/nzbcast/tv"
    mv "$WORK/server" "$KIOSK_HOME/nzbcast/server"
    mv "$WORK/dist" "$KIOSK_HOME/nzbcast/tv"
    cp -r "$WORK/deploy/mpv/." "$config/mpv/"
    cp -r "$WORK/deploy/sway/." "$config/sway/"
    # Restarting WirePlumber breaks a running Moonlight stream, so only when its rules changed.
    local audio_changed=false
    diff -qr "$WORK/deploy/wireplumber" "$config/wireplumber" >/dev/null 2>&1 || audio_changed=true
    cp -r "$WORK/deploy/wireplumber/." "$config/wireplumber/"
    cp "$WORK/deploy/nzbcast-server.service" "$WORK/deploy/wayvnc.service" "$config/systemd/user/"
    chown -R kiosk:kiosk "$KIOSK_HOME/nzbcast" "$config"

    step "Setting up the kiosk session"
    cat > /etc/pam.d/kiosk <<'EOF'
auth     required pam_unix.so nullok
account  required pam_unix.so
session  required pam_unix.so
session  required pam_systemd.so
EOF
    install -m 644 "$WORK/deploy/kiosk@.service" /etc/systemd/system/
    systemctl daemon-reload
    systemctl set-default graphical.target
    systemctl disable getty@tty1.service 2>/dev/null || true
    systemctl enable kiosk@tty1.service

    step "Starting NzbCast"
    kiosk_systemctl daemon-reload
    kiosk_systemctl enable nzbcast-server wayvnc
    kiosk_systemctl restart nzbcast-server
    if $audio_changed; then kiosk_systemctl restart wireplumber; fi
    if systemctl is-active -q kiosk@tty1; then
        # The TV app reads its jars lazily, so it must not keep running on the replaced ones; sway starts it again.
        pkill -u kiosk -f '^java .*[n]zbcast.tv.MainKt' || true
    else
        systemctl start kiosk@tty1
    fi
    # Audio: WirePlumber may prefer the analog jack, which reports itself available with nothing plugged in. If the
    # TV is silent, pick its HDMI profile once in the kiosk session (wpctl status, then wpctl set-profile).
}

# Only the server, as a system service under its own user, for watching in a browser.
install_server_only() {
    step "Setting up user nzbcast"
    id nzbcast >/dev/null 2>&1 ||
        useradd --system --home-dir /var/lib/nzbcast --shell /usr/sbin/nologin nzbcast
    # The GPU, for converting video a browser cannot play.
    join_groups nzbcast video render
    install -d -o nzbcast -g nzbcast -m 700 /etc/nzbcast /var/lib/nzbcast

    step "Installing the server"
    mkdir -p "$SERVER_HOME"
    rm -rf "$SERVER_HOME/server"
    mv "$WORK/server" "$SERVER_HOME/server"
    install -m 644 "$WORK/deploy/nzbcast.service" /etc/systemd/system/
    systemctl daemon-reload

    step "Starting NzbCast"
    systemctl enable nzbcast
    systemctl restart nzbcast
}

# Kiosk or server only, asked on the terminal: under `curl | bash` standard input is the script itself.
ask_mode() {
    { : < /dev/tty; } 2>/dev/null || fail "No terminal to ask on; run with --kiosk or --server-only."
    echo >&2
    echo "Make this machine a TV box? It then shows the TV app fullscreen on its screen, driven by a controller," >&2
    echo "with Moonlight for games. Otherwise it runs only the server, watched in a browser." >&2
    local answer
    read -r -p "TV box? [y/N] " answer < /dev/tty
    case "$answer" in [yY]*) echo kiosk ;; *) echo server-only ;; esac
}

# Adds the user to each group this machine has; render, for one, exists only with a GPU driver.
join_groups() {
    local user=$1 group
    shift
    for group in "$@"; do
        if getent group "$group" >/dev/null; then usermod -aG "$group" "$user"; fi
    done
}

kiosk_systemctl() { systemctl --user --machine=kiosk@.host "$@"; }

step() { printf '\n== %s\n' "$1"; }

fail() { echo "$1" >&2; exit 1; }

main "$@"
