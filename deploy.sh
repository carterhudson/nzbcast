#!/bin/bash
# Build both apps and copy them to the box. Usage: ./deploy.sh [user@host]
set -euo pipefail
HOST=${1:-kiosk@192.168.4.141}
cd "$(dirname "$0")"
# `./gradlew deploy` builds first and sets SKIP_BUILD, so Gradle is not started again from inside itself.
[ -n "${SKIP_BUILD:-}" ] || ./gradlew -q :server:installDist :tv:dist
# One-time move from the project's old name, SlothStream: keeps settings, watch progress and My List. Delete this
# block once no box has a ~/slothstream folder.
ssh "$HOST" 'bash -s' <<'MIGRATE'
set -e
[ -d slothstream ] || exit 0
tar czf "slothstream-backup-$(date +%s).tgz" .config/slothstream .local/share/slothstream
systemctl --user disable --now slothstream-server 2>/dev/null || true
rm -f .config/systemd/user/slothstream-server.service
[ -e nzbcast ] || mv slothstream nzbcast
[ -e .config/nzbcast ] || mv .config/slothstream .config/nzbcast
[ -e .local/share/nzbcast ] || mv .local/share/slothstream .local/share/nzbcast
sed -i 's/^SLOTHSTREAM_/NZBCAST_/' .config/nzbcast/server.env
rm -rf .config/mpv/scripts/slothstream_osd
# sway runs its config's exec lines only at startup, so swap the TV app's restart loop for the renamed one by hand.
pkill -f 'while :; do java -cp "/home/kiosk/[s]lothstream' || true
pkill -f '^java .*[s]lothstream.tv.MainKt' || true
SWAYSOCK=$(ls /run/user/"$(id -u)"/sway-ipc.*.sock | head -1) swaymsg exec \
    "sh -c 'while :; do java -cp \"/home/kiosk/nzbcast/tv/lib/*\" nzbcast.tv.MainKt; sleep 1; done'" >/dev/null
MIGRATE
ssh "$HOST" 'mkdir -p nzbcast'
rsync -a --delete server/build/install/server/ "$HOST:nzbcast/server/"
rsync -a --delete tv/build/dist/ "$HOST:nzbcast/tv/"
rsync -a deploy/mpv/ "$HOST:.config/mpv/"
rsync -a deploy/sway/ "$HOST:.config/sway/"
# Restarting WirePlumber picks up changed audio rules, but it breaks a running Moonlight stream, so only on a change.
if [ -n "$(rsync -ai deploy/wireplumber/ "$HOST:.config/wireplumber/")" ]; then
    ssh "$HOST" 'systemctl --user restart wireplumber'
fi
rsync -a deploy/nzbcast-server.service "$HOST:.config/systemd/user/"
ssh "$HOST" 'systemctl --user daemon-reload && systemctl --user enable -q nzbcast-server && systemctl --user restart nzbcast-server'
# The TV app reads its jars lazily, so it must not keep running on the replaced ones. The sway config starts it
# again with the new jars.
ssh "$HOST" 'pkill -f "^java .*[s]lothstream.tv.MainKt" || true'
