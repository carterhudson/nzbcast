# NzbCast

A self-hosted living-room streamer. One Linux box under the TV runs both apps: a Ktor server that finds and
streams Usenet releases, and a fullscreen Compose Desktop app driven by a game controller that plays them in mpv.
The TV app also launches Moonlight (Flatpak) for game streaming.

The GitHub wiki (https://github.com/carterhudson/nzbcast/wiki, cloned from
`https://github.com/carterhudson/nzbcast.wiki.git`) explains how each part works and records every significant
decision in its Decision Log. Read it before changing a design, and add to its Decision Log when you make one.

## Modules

| Module | What it is | Entry point |
|---|---|---|
| `shared` | `@Serializable` models shared by server and TV (`nzbcast.shared`), multiplatform (JVM and wasm) | none |
| `ui` | The screens, view models and navigation, multiplatform (JVM and wasm) so a browser can run them too | none |
| `web` | The same app in a browser (WebAssembly); the server serves its build at `/app/` | `nzbcast.web.MainKt` |
| `server` | Ktor CIO server on port 8700, Koin DI, Exposed + SQLite | `nzbcast.server.MainKt` |
| `tv` | Compose Desktop (Material 3) TV app | `nzbcast.tv.MainKt` |

Four libraries live in their own repos and come from Maven Central: `usenet-kotlin` (streaming), `linux-gamepad-kotlin`
(controller), `mpv-ipc-kotlin` (player) and `gamestream-kotlin` (the gaming PC). A checkout of one beside this repo
replaces its published version (`settings.gradle.kts` includes it as a composite build when present). Releases build
all four from source this way: the release workflow clones each at the `v` tag of its version in `libs.versions.toml`,
so a release never waits on Maven Central.

Kotlin 2.5, JVM toolchain 17. Versions live in `gradle/libs.versions.toml`.

### server (`server/src/main/kotlin/nzbcast/server`)

- `Main.kt`: Koin module and routing. `/health` returns `unconfigured` when required settings are missing, which
  sends the TV to its Settings screen.
- `Settings.kt`: all configuration comes from environment variables, read once at startup. The systemd unit loads
  them from `~/.config/nzbcast/server.env`. Missing values do not stop the server; `settings/` serves a web form
  that writes that file.
- `catalog/`: TMDB (metadata, recommendations) and optional OMDb (Rotten Tomatoes) lookups.
- `sources/`: Newznab indexer search, release parsing and ranking, language preferences.
- `playback/`: `PlaybackService` picks a release and streams it straight from Usenet. It races several releases at
  once and lets a better-ranked one catch up. A release packed so it cannot stream counts as dead.
- Streaming lives in the `usenet-kotlin` library (`io.github.carterhudson.usenet`). `usenet-core`: NZB parsing,
  yEnc, the NNTP connection pool and RAR volume reading behind `UsenetClient.open(nzb)` and `bytes(file, range)`.
  `usenet-ktor`: `StreamRegistry` and `streamRoutes`, which serve `/stream/{id}` with HTTP ranges. Change and test it
  in that repo.
- `library/`: SQLite stores for watch progress, My List, and failed releases (`~/.local/share/nzbcast/library.db`).
- `remote/`: the phone remote page. A phone types a search that the TV picks up.
- `browser/`: playback in a browser. `/play/{id}` serves a registered stream as it is, or as fragmented MP4 from
  ffmpeg (remuxed, or transcoded on the box's GPU through VAAPI).

### ui (`ui/src/commonMain/kotlin/nzbcast/tv`) and tv (`tv/src/main/kotlin/nzbcast/tv`)

Both keep the `nzbcast.tv` packages. `ui` holds everything that runs anywhere, in common code with no `java.`
imports; `tv` holds what needs the box (mpv, the gamepad, Bluetooth, PipeWire, Moonlight, AWT) and `Main.kt`.
`ui` reaches the box only through interfaces `tv` implements: `VideoPlayer` (mpv), `KeyValueStore` (Java
preferences and `tv.properties`), `AudioOutputControl` and `ControllerList` (null elsewhere, which hides those
Settings pages), the pad's presses as a `Flow<PadButton>`, and `LocalQrCode`. Fonts are Compose resources in
`ui/src/commonMain/composeResources`.

- `Main.kt` wires everything by hand (no DI). `nav/` holds `Navigator`, `AppNavHost`, the `Screen` routes and
  `SideMenu`. The menu never takes focus: while open, Main steps it with the pad and focus waits on the screen.
- One package per screen: `home`, `search`, `detail`, `sources`, `settings` in `ui`; `games`, `pairing` in `tv`.
  Each has a `*Route`, a `*Screen` and, where it loads data, a `*ViewModel`.
- View models are plain classes that take a `CoroutineScope` from `ui/rememberViewModelScope()`. That scope runs on
  `Dispatchers.Main` (Swing's event thread) on purpose; see the KDoc there before changing it.
- `data/ServerApi.kt`: Ktor client for the server, given its base URL and HTTP engine. The TV's `Main` reads
  `NZBCAST_SERVER`, default `http://localhost:8700`.
- `input/`: `GamepadReader` (tv) reads the controller through `linux-gamepad`; `withGestures` (ui) turns button
  ups and downs into presses with repeats and holds; `GamepadNavigation` (ui) maps presses to focus moves.
  Keyboard works too (Escape or right click goes back).
- `player/`: mpv is a separate process. `AppLauncher.kt` (package root) starts mpv and Moonlight, and `MpvRemote`
  drives mpv through `mpv-ipc` over the IPC socket `$XDG_RUNTIME_DIR/nzbcast-mpv.sock`. The on-screen player
  controls are a Lua script, not Compose.
- `moonlight/`: launches the Moonlight Flatpak and tunes its stream settings between sessions. `PairedHost` asks the
  gaming PC what is running through `gamestream`.
- `ui/`: theme, shared components (rows, focus ring, image loading, spinner). Colours come from the viewer's
  `Palette` (`ThemeStore`, `~/.config/nzbcast/tv.properties`) through `AppColors`' role names.

### web (`web/src/wasmJsMain/kotlin/nzbcast/web`)

`Main.kt` runs `ui`'s `App` against the server that served the page. The browser stands in for the box:
`BrowserVideoPlayer` and `PlayerOverlay` play through the server's `/play` in a video element over the page,
`LocalStorageStore` keeps settings, and the keyboard and the Gamepad API become button events. Compose reads keys
from its canvas, so `pressEnter` focuses it before sending Enter. Games and Pairing are TV-only. Linking for wasm
needs the compiler heap set in `gradle.properties`.

### deploy

- `deploy/kiosk@.service`: runs sway on tty1 as user `kiosk`. `deploy/sway/config` makes every window fullscreen
  and starts the TV app in a restart loop. Sway, not cage, because Moonlight needs pointer constraints to capture
  the mouse.
- `deploy/nzbcast-server.service`: user unit for the server.
- `deploy/nzbcast-port80.service`: an nftables redirect from port 80 to the server, so the browser address needs no
  port.
- `install.sh` (repo root, attached to each release): installs or updates a box from the latest release's archives,
  as root. Two modes: `--kiosk` (user `kiosk`, the sway session on tty1, the TV app, the server as a user unit) or
  `--server-only` (system user `nzbcast`, `/opt/nzbcast`, `deploy/nzbcast.service`, settings in `/etc/nzbcast`, the
  library in `/var/lib/nzbcast`); it asks when given neither. Both get the `nzbcast` host name with Avahi, so the
  browser app is at http://nzbcast.local. `deploy.sh` stays for development builds of the kiosk.
- `uninstall.sh` (repo root, attached to each release): undoes `install.sh`, keeping settings and the library unless
  given `--purge`. Packages, the user and the host name stay.
- `deploy/wayvnc.service`: the remote view of the TV screen, local only.
- `deploy/mpv/`: `mpv.conf`, `input.conf`, and `scripts/nzbcast_osd/` (the player controls). Copied to
  `~/.config/mpv/` on the box.
- `deploy/mpv-render/render.sh`: renders the mpv controls to PNGs headlessly, run on the box.
- `deploy/wireplumber/`: audio routing rules (for example, never route sound to a controller).

## Commands

```bash
./gradlew :server:test                  # server tests (sources, catalog, library)
./gradlew :ui:jvmTest :tv:test          # TV tests (shared screens, then the box-only parts)
./gradlew :server:run                   # run the server locally; set the env vars from Settings.kt first
./gradlew :tv:run                       # run the TV app on the Mac; set NZBCAST_SERVER to point at a server
./gradlew :web:wasmJsBrowserDistribution  # build the browser app; :server:installDist runs it and bundles the result
./gradlew :tv:renderScreens             # render screens with live data to tv/build/screens (design review)
./gradlew deploy [-Phost=user@host]     # build, then deploy.sh: rsync to the box (default kiosk@192.168.4.141), restart both apps
./deploy.sh [user@host]                 # the same without Gradle in front
git tag vX.Y.Z && git push origin vX.Y.Z  # GitHub release: archives and install.sh (.github/workflows/release.yml)
```

## Gotchas

- `:tv:dist`, not the application plugin's install, builds the TV app. Compose ships jars with the same file name
  under different groups, so `dist` prefixes each jar with its group. The box launches with `java -cp 'lib/*'`.
- `tv` depends on both the macOS arm64 and Linux x64 Skia runtimes, so one build runs on the Mac and on the box.
- `deploy.sh` restarts WirePlumber only when its rules changed: a restart breaks a running Moonlight stream.
- `deploy.sh` kills the TV app after copying jars, because it reads them lazily. The sway config's loop starts
  the new build. The `pkill` pattern starts at `^java` so it spares that loop, and uses `[n]zbcast` so it does
  not match its own shell.
- Secrets (`TMDB_READ_TOKEN`, indexer and Usenet credentials) live only in `server.env` on the box.
  Never commit them.
- The TV owns volume. WirePlumber's chosen HDMI profile and full volume are set once on the box, not in the repo.
- Remote view of the TV: wayvnc listens on `127.0.0.1:5900` on the box; reach it through an SSH tunnel.

## Conventions

- Commit messages are one plain sentence describing the user-visible effect ("Show when playback will end in the
  player controls"). One topic per commit.
- One top-level type per file. Split screens into files by section (see `detail/`, `home/`).
- Use theme colours and the shared components in `ui/` rather than literals.
- Previews use Compose Multiplatform's `@Preview`, not the desktop-only one.
