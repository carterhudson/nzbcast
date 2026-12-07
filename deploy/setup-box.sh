#!/bin/bash
# One-time box setup, run as root on the Ubuntu box: packages, kiosk unit, server user service.
# Assumes the install created user "kiosk".
set -euxo pipefail
export DEBIAN_FRONTEND=noninteractive
HERE=$(dirname "$0")

apt-get update
apt-get install -y openjdk-21-jre cage bluez flatpak pipewire pipewire-pulse wireplumber
flatpak remote-add --if-not-exists flathub https://dl.flathub.org/repo/flathub.flatpakrepo
flatpak install -y --noninteractive flathub com.moonlight_stream.Moonlight

usermod -aG video,render,input,audio,bluetooth kiosk
loginctl enable-linger kiosk
systemctl enable --now bluetooth

cat > /etc/pam.d/cage <<'EOF'
auth     required pam_unix.so nullok
account  required pam_unix.so
session  required pam_unix.so
session  required pam_systemd.so
EOF

install -m 644 "$HERE/cage@.service" /etc/systemd/system/cage@.service
install -d -o kiosk -g kiosk /home/kiosk/.config/systemd/user
install -m 644 -o kiosk -g kiosk "$HERE/slothstream-server.service" /home/kiosk/.config/systemd/user/

systemctl daemon-reload
systemctl set-default graphical.target
systemctl disable getty@tty1.service || true
systemctl enable cage@tty1.service
sudo -u kiosk XDG_RUNTIME_DIR=/run/user/$(id -u kiosk) systemctl --user enable slothstream-server
