# SlothStream

A self-hosted living-room streamer. One Linux box under the TV runs both apps: a Ktor server that finds and
streams Usenet releases, and a fullscreen Compose Desktop app driven by a game controller that plays them in mpv.
The TV app also launches Moonlight (Flatpak) for game streaming.

## Modules

| Module | What it is | Entry point |
|---|---|---|
| `shared` | `@Serializable` models shared by server and TV (`slothstream.shared`) | none |
| `server` | Ktor CIO server on port 8700, Koin DI, Exposed + SQLite | `slothstream.server.MainKt` |
| `tv` | Compose Desktop (Material 3) TV app | `slothstream.tv.MainKt` |
| `usenet-core` | Streaming library (`io.github.carterhudson.usenet`), to be published | none |
| `usenet-ktor` | Serves `usenet-core` files over Ktor with byte ranges (`io.github.carterhudson.usenet.ktor`) | none |

Kotlin 2.5, JVM toolchain 17. Versions live in `gradle/libs.versions.toml`.

### server (`server/src/main/kotlin/slothstream/server`)

- `Main.kt`: Koin module and routing. `/health` returns `unconfigured` when required settings are missing, which
  sends the TV to its Settings screen.
- `Settings.kt`: all configuration comes from environment variables, read once at startup. The systemd unit loads
  them from `~/.config/slothstream/server.env`. Missing values do not stop the server; `settings/` serves a web form
  that writes that file.
- `catalog/`: TMDB (metadata, recommendations) and optional OMDb (Rotten Tomatoes) lookups.
- `sources/`: Newznab indexer search, release parsing and ranking, language preferences.
- `playback/`: `PlaybackService` picks a release and streams it straight from Usenet. It races several releases at
  once and lets a better-ranked one catch up. A release packed so it cannot stream counts as dead.
- Streaming lives in two library modules, meant to be published. `usenet-core`: NZB parsing, yEnc, the NNTP
  connection pool and RAR volume reading behind `UsenetClient.open(nzb)` and `bytes(file, range)`. `usenet-ktor`:
  `StreamRegistry` and `streamRoutes`, which serve `/stream/{id}` with HTTP ranges. Both use `explicitApi()`; keep
  internals `internal`. Best-tested part of the repo.
- `library/`: SQLite stores for watch progress, My List, and failed releases (`~/.local/share/slothstream/library.db`).
- `remote/`: the phone remote page. A phone types a search that the TV picks up.

### tv (`tv/src/main/kotlin/slothstream/tv`)

- `Main.kt` wires everything by hand (no DI). `nav/` holds `Navigator`, `AppNavHost`, the `Screen` routes and
  `SideMenu`. The menu never takes focus: while open, Main steps it with the pad and focus waits on the screen.
- One package per screen: `home`, `search`, `games`, `detail`, `sources`, `settings`, `pairing`. Each has a
  `*Route`, a `*Screen` and, where it loads data, a `*ViewModel`.
- View models are plain classes that take a `CoroutineScope` from `ui/rememberViewModelScope()`. That scope runs on
  `Dispatchers.Main` (Swing's event thread) on purpose; see the KDoc there before changing it.
- `data/ServerApi.kt`: Ktor client for the server. Base URL from `SLOTHSTREAM_SERVER`, default `http://localhost:8700`.
- `input/`: `GamepadReader` reads the controller; `GamepadNavigation` maps it to focus moves. Keyboard works too
  (Escape or right click goes back).
- `player/`: mpv is a separate process. `AppLauncher.kt` (package root) starts mpv and Moonlight, and `MpvRemote` drives it over the IPC socket
  `$XDG_RUNTIME_DIR/slothstream-mpv.sock`. The on-screen player controls are a Lua script, not Compose.
- `moonlight/`: launches the Moonlight Flatpak and tunes its stream settings between sessions.
- `ui/`: theme, shared components (rows, focus ring, image loading, spinner). Colours come from the viewer's
  `Palette` (`ThemeStore`, `~/.config/slothstream/tv.properties`) through `SlothColors`' role names.

### deploy

- `deploy/kiosk@.service`: runs sway on tty1 as user `kiosk`. `deploy/sway/config` makes every window fullscreen
  and starts the TV app in a restart loop. Sway, not cage, because Moonlight needs pointer constraints to capture
  the mouse.
- `deploy/slothstream-server.service`: user unit for the server.
- `deploy/setup-box.sh`: one-time box setup, including audio and wayvnc notes.
- `deploy/mpv/`: `mpv.conf`, `input.conf`, and `scripts/slothstream_osd/` (the player controls). Copied to
  `~/.config/mpv/` on the box.
- `deploy/mpv-render/render.sh`: renders the mpv controls to PNGs headlessly, run on the box.
- `deploy/wireplumber/`: audio routing rules (for example, never route sound to a controller).

## Commands

```bash
./gradlew :server:test                  # server tests (sources, catalog, library)
./gradlew :usenet-core:test :usenet-ktor:test  # streaming library tests (NNTP, yEnc, RAR, client, ranges)
./gradlew :tv:test                      # TV tests
./gradlew :server:run                   # run the server locally; set the env vars from Settings.kt first
./gradlew :tv:run                       # run the TV app on the Mac; set SLOTHSTREAM_SERVER to point at a server
./gradlew :tv:renderScreens             # render screens with live data to tv/build/screens (design review)
./gradlew deploy [-Phost=user@host]     # build, then deploy.sh: rsync to the box (default kiosk@192.168.4.141), restart both apps
./deploy.sh [user@host]                 # the same without Gradle in front
```

## Gotchas

- `:tv:dist`, not the application plugin's install, builds the TV app. Compose ships jars with the same file name
  under different groups, so `dist` prefixes each jar with its group. The box launches with `java -cp 'lib/*'`.
- `tv` depends on both the macOS arm64 and Linux x64 Skia runtimes, so one build runs on the Mac and on the box.
- `deploy.sh` restarts WirePlumber only when its rules changed: a restart breaks a running Moonlight stream.
- `deploy.sh` kills the TV app after copying jars, because it reads them lazily. The sway config's loop starts
  the new build. The `pkill` pattern starts at `^java` so it spares that loop, and uses `[s]lothstream` so it does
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
