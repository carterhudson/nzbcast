#!/bin/bash
# Build both apps and copy them to the box. Usage: ./deploy.sh [user@host]
set -euo pipefail
HOST=${1:-kiosk@192.168.4.141}
cd "$(dirname "$0")"
./gradlew -q :server:installDist :tv:dist
ssh "$HOST" 'mkdir -p slothstream'
rsync -a --delete server/build/install/server/ "$HOST:slothstream/server/"
rsync -a --delete tv/build/dist/ "$HOST:slothstream/tv/"
rsync -a deploy/mpv/ "$HOST:.config/mpv/"
rsync -a deploy/wireplumber/ "$HOST:.config/wireplumber/"
# Picks up audio device rules; sound pauses for a moment while it restarts.
ssh "$HOST" 'systemctl --user restart wireplumber'
ssh "$HOST" 'systemctl --user restart slothstream-server'
# The TV app reads its jars lazily, so it must not keep running on the replaced ones. Ending it ends cage,
# which systemd (Restart=always) starts again with the new jars.
ssh "$HOST" 'pkill -f "[s]lothstream.tv.MainKt" || true'
