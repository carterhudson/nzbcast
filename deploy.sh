#!/bin/bash
# Build both apps and copy them to the box. Usage: ./deploy.sh [user@host]
set -euo pipefail
HOST=${1:-kiosk@192.168.4.141}
cd "$(dirname "$0")"
# `./gradlew deploy` builds first and sets SKIP_BUILD, so Gradle is not started again from inside itself.
[ -n "${SKIP_BUILD:-}" ] || ./gradlew -q :server:installDist :tv:dist
ssh "$HOST" 'mkdir -p slothstream'
rsync -a --delete server/build/install/server/ "$HOST:slothstream/server/"
rsync -a --delete tv/build/dist/ "$HOST:slothstream/tv/"
rsync -a deploy/mpv/ "$HOST:.config/mpv/"
rsync -a deploy/sway/ "$HOST:.config/sway/"
# Restarting WirePlumber picks up changed audio rules, but it breaks a running Moonlight stream, so only on a change.
if [ -n "$(rsync -ai deploy/wireplumber/ "$HOST:.config/wireplumber/")" ]; then
    ssh "$HOST" 'systemctl --user restart wireplumber'
fi
ssh "$HOST" 'systemctl --user restart slothstream-server'
# The TV app reads its jars lazily, so it must not keep running on the replaced ones. The sway config starts it
# again with the new jars.
ssh "$HOST" 'pkill -f "^java .*[s]lothstream.tv.MainKt" || true'
