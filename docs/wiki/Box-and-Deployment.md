# Box and Deployment

How a fresh Ubuntu PC becomes a SlothStream box, and how new builds reach it. Source: `deploy/`, `deploy.sh`.

## Requirements

- An x86-64 PC that Ubuntu supports, with hardware video decoding for High Efficiency Video Coding (HEVC). Intel
  graphics with the `intel-media-va-driver` package (Video Acceleration API (VA-API)) is what the setup script
  installs; other GPUs need their own driver package.
- HDMI to the TV, directly or through an AV receiver.
- Bluetooth for the controller.
- A token for The Movie Database (TMDB) API, a Newznab indexer, and a Usenet
  provider account. SlothStream includes none of these.

## One-time setup

`deploy/setup-box.sh`, run as root on a fresh Ubuntu install that has a user named `kiosk`:

1. Installs OpenJDK 21's runtime, sway, Xwayland, BlueZ, Flatpak, PipeWire
   (`pipewire-pulse`, `pipewire-alsa`), WirePlumber, mpv and the Intel VA-API driver.
2. Installs Moonlight from Flathub.
3. Adds `kiosk` to the `video`, `render`, `input`, `audio` and `bluetooth` groups. `input` lets the TV app read
   controllers from `/dev/input`; `bluetooth` lets it pair them.
4. Enables lingering for `kiosk`, so its user services run without a login.
5. Writes a Pluggable Authentication Modules (PAM) file, `/etc/pam.d/kiosk`, for the kiosk session.
6. Installs `kiosk@.service` and the server's user unit, sets the default target to graphical, replaces the
   console login on tty1 with the kiosk, and enables the server.
7. Optionally installs wayvnc for remote viewing (below).

Audio needs one manual step per box, described in the script: pick the HDMI card's profile (for example 5.1
surround) and set full volume once, since the TV or receiver owns volume. WirePlumber remembers both.

## The kiosk session

```
systemd: kiosk@tty1.service  (User=kiosk, PAMName=kiosk, Restart=always)
   -> sway  (~/.config/sway/config)
        - no bar, borders or gaps; every new window fullscreen and focused
        - seat * hide_cursor 3000
        - imports WAYLAND_DISPLAY into the user manager, restarts wayvnc
        - exec: while :; do java -cp ".../tv/lib/*" slothstream.tv.MainKt; sleep 1; done
```

- **Sway** is a tiling Wayland compositor. Configured this way it behaves like a single-app kiosk: the TV app
  fills the screen, and mpv and Moonlight open fullscreen on top of it. When either exits, the TV app is visible
  again. Sway supports the pointer-constraints and relative-pointer protocols Moonlight needs to capture the mouse
  for games, and hides the cursor after three seconds idle.
- **The restart loop** inside sway restarts the TV app whenever it exits, without restarting sway. A crash or a
  deploy costs a second, and the remote viewer stays connected.
- **Capabilities.** The unit drops `CAP_WAKE_ALARM`, which the session otherwise inherits: Flatpak's `bwrap` refuses
  to start with any capability, and Moonlight is a Flatpak.

## The server unit

`deploy/slothstream-server.service` is a systemd user unit for `kiosk`. It loads
`~/.config/slothstream/server.env`, runs `~/slothstream/server/bin/server`, and restarts on exit
(`Restart=always`), which is also how a saved settings form takes effect.

## Audio

- Sound goes through PipeWire with WirePlumber as its session manager. The TV app plays its navigation tick
  through Advanced Linux Sound Architecture (ALSA), which `pipewire-alsa` routes into PipeWire.
- `deploy/wireplumber/` holds rules. One disables the DualSense controller's audio device, which would otherwise
  take the sound when the controller connects.
- Settings, Audio switches the HDMI card's PipeWire profile between stereo, 5.1 and 7.1.

## Deploying

```bash
./gradlew deploy                      # build, then deploy.sh to the default host
./gradlew deploy -Phost=user@host     # another box
./deploy.sh [user@host]               # without Gradle in front
```

`deploy.sh`:

1. Builds `:server:installDist` and `:tv:dist`. `dist`, not the application plugin's install, builds the TV app:
   Compose ships jars (Java archives) with the same file name under different groups, so `dist` prefixes each jar
   with its group, and the box launches with `java -cp 'lib/*'`.
2. Copies the server, the TV app, `deploy/mpv/` and `deploy/sway/` with rsync.
3. Copies `deploy/wireplumber/` and restarts WirePlumber only if a rule changed: a restart breaks a running
   Moonlight stream.
4. Restarts the server.
5. Kills the TV app (`pkill -f "^java .*[s]lothstream.tv.MainKt"`), because the JVM reads
   jars lazily and must not keep running on replaced ones. Sway's restart loop starts the new build. The pattern
   starts at `^java` so it spares the loop's shell, whose command line names the same class, and uses
   `[s]lothstream` so it does not match its own shell.

The `tv` module depends on both the macOS arm64 and Linux x64 Skia runtimes, so one build runs on a Mac for
development and on the box.

## Remote viewing

wayvnc, a Virtual Network Computing (VNC) server for wlroots compositors, runs as a user service on
`127.0.0.1:5900`, reachable only through an SSH tunnel. Its unit takes `WAYLAND_DISPLAY` from the
sway config, which imports the variable and restarts wayvnc, because sway's socket name can change between starts.
A right click in the viewer goes back.

Screenshots for debugging: `grim`, run as `kiosk` with sway's `WAYLAND_DISPLAY`.

## Secrets

TMDB, Open Movie Database (OMDb), indexer and Usenet credentials live only in `server.env` on the box. They are
never committed, never sent back to the settings form, and never sent to the TV app.
