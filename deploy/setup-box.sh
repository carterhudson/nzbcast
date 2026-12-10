#!/bin/bash
# One-time box setup, run as root on the Ubuntu box: packages, kiosk unit, server user service.
# Assumes the install created user "kiosk".
set -euxo pipefail
export DEBIAN_FRONTEND=noninteractive
HERE=$(dirname "$0")

apt-get update
apt-get install -y openjdk-21-jre sway xwayland bluez flatpak pipewire pipewire-pulse pipewire-alsa wireplumber mpv intel-media-va-driver \
  avahi-daemon nftables wayvnc
flatpak remote-add --if-not-exists flathub https://dl.flathub.org/repo/flathub.flatpakrepo
flatpak install -y --noninteractive flathub com.moonlight_stream.Moonlight

usermod -aG video,render,input,audio,bluetooth kiosk
loginctl enable-linger kiosk
systemctl enable --now bluetooth

cat > /etc/pam.d/kiosk <<'EOF'
auth     required pam_unix.so nullok
account  required pam_unix.so
session  required pam_unix.so
session  required pam_systemd.so
EOF

# mpv's on-screen controls (deploy/mpv/scripts/nzbcast_osd) and the sway config arrive with ./deploy.sh.
sudo -u kiosk mkdir -p /home/kiosk/.config/mpv /home/kiosk/.config/sway

install -m 644 "$HERE/kiosk@.service" /etc/systemd/system/kiosk@.service
install -d -o kiosk -g kiosk /home/kiosk/.config/systemd/user
install -m 644 -o kiosk -g kiosk "$HERE/nzbcast-server.service" /home/kiosk/.config/systemd/user/

systemctl daemon-reload
systemctl set-default graphical.target
systemctl disable getty@tty1.service || true
systemctl enable kiosk@tty1.service
sudo -u kiosk XDG_RUNTIME_DIR=/run/user/$(id -u kiosk) systemctl --user enable nzbcast-server

# The browser app at http://nzbcast.local: Avahi announces the host name on the home network, and port 80 goes to the
# server. NZBCAST_HOSTNAME picks another name.
NAME=${NZBCAST_HOSTNAME:-nzbcast}
hostnamectl set-hostname "$NAME"
if grep -q '^127\.0\.1\.1' /etc/hosts; then
  sed -i "s/^127\.0\.1\.1.*/127.0.1.1 $NAME/" /etc/hosts
else
  echo "127.0.1.1 $NAME" >> /etc/hosts
fi
systemctl enable --now avahi-daemon
systemctl restart avahi-daemon
install -m 644 "$HERE/nzbcast-port80.service" /etc/systemd/system/
systemctl daemon-reload
systemctl enable --now nzbcast-port80
# With ufw on, let in the server and the name lookups.
if command -v ufw >/dev/null && ufw status | grep -q active; then
  ufw allow 8700/tcp
  ufw allow 5353/udp
fi

# Audio: WirePlumber prefers the analog jack, which reports itself available with nothing plugged in.
# Once, in the kiosk session: pick an HDMI profile (output:hdmi-surround for 5.1) and full volume (the TV owns volume).
# WirePlumber stores both in ~/.local/state/wireplumber/.
#   wpctl status                                   # find the card id under Audio > Devices
#   wpctl set-profile <card-id> <index of output:hdmi-surround>
#   wpctl set-volume @DEFAULT_AUDIO_SINK@ 1.0

# Remote view of the TV screen: wayvnc on localhost only, reached through an SSH tunnel (alias mvnc on the Mac).
cat > /home/kiosk/.config/systemd/user/wayvnc.service <<'UNIT'
[Unit]
Description=VNC view of the kiosk screen, local only (reach it through an SSH tunnel)

[Service]
# WAYLAND_DISPLAY comes from the sway config, which imports it and restarts this unit.
ExecStart=/usr/bin/wayvnc 127.0.0.1 5900
# Kiosk restarts take the Wayland socket away; keep retrying until sway restarts this unit.
Restart=always
RestartSec=5

[Install]
WantedBy=default.target
UNIT
chown kiosk:kiosk /home/kiosk/.config/systemd/user/wayvnc.service
sudo -u kiosk XDG_RUNTIME_DIR=/run/user/$(id -u kiosk) systemctl --user enable wayvnc
