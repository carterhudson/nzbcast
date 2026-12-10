# NzbCast

A self-hosted living-room streamer. One Linux box under the TV finds releases on Usenet and plays them straight away,
with nothing downloaded first. You drive it from the couch with a game controller.

- **Server** (`server`): a Ktor server on port 8700. It searches a Newznab indexer, ranks the releases, and streams
  the best one from your Usenet provider over HTTP. It races several releases at once, so a dead post costs seconds,
  not a retry. Titles, artwork and recommendations come from TMDB (The Movie Database).
- **TV app** (`tv`): a fullscreen Compose Desktop app for the controller. It browses, searches and keeps your watch
  progress and My List, then plays in mpv. It also launches Moonlight for game streaming.
- **Phone remote**: open the remote page on a phone on the same network to type or dictate a search for the TV.

NzbCast is built on four libraries from the same author:

- [usenet-kotlin](https://github.com/carterhudson/usenet-kotlin): streams files straight from Usenet.
- [linux-gamepad-kotlin](https://github.com/carterhudson/linux-gamepad-kotlin): reads the controller from Linux evdev.
- [mpv-ipc-kotlin](https://github.com/carterhudson/mpv-ipc-kotlin): drives mpv over its IPC (inter-process
  communication) socket.
- [gamestream-kotlin](https://github.com/carterhudson/gamestream-kotlin): asks the gaming PC what is running and quits
  it.

## What you need

- A Usenet provider and a Newznab indexer (an API URL and key).
- A TMDB API read access token. An OMDb (Open Movie Database) key is optional and adds Rotten Tomatoes scores.
- For the box: Ubuntu with Java 21, sway, mpv and PipeWire. `deploy/setup-box.sh` installs these.
- To build: JDK 17 or newer.

## Set up a box

1. Install Ubuntu and create a user named `kiosk`.
2. Copy `deploy/` to the box and run `sudo deploy/setup-box.sh` once. It names the box `nzbcast` on your network
   (set `NZBCAST_HOSTNAME` for another name), so the browser app is at http://nzbcast.local.
3. From your computer, run `./gradlew deploy -Phost=kiosk@<box address>`. It builds both apps, copies them over and
   restarts them.
4. The TV opens Settings until the server is configured. Fill in the form, or write
   `~/.config/nzbcast/server.env` on the box yourself:

```bash
TMDB_READ_TOKEN=...
NEWZNAB_URL=https://indexer.example/api
NEWZNAB_API_KEY=...
USENET_HOST=news.example.com
USENET_PORT=563            # optional, default 563
USENET_USER=...
USENET_PASS=...
USENET_CONNECTIONS=20      # optional, default 20
OMDB_API_KEY=...           # optional
NZBCAST_LANGUAGE=en        # optional, preferred audio language
```

Watch progress, My List and failed releases are kept in `~/.local/share/nzbcast/library.db`.

## Run on a computer

```bash
./gradlew :server:run      # set the variables above in the environment first
./gradlew :tv:run          # NZBCAST_SERVER points at a server, default http://localhost:8700
```

Keyboard works in place of a controller: arrows move, Enter selects, Escape or right click goes back.

## Documentation

The [wiki](https://github.com/carterhudson/nzbcast/wiki) covers the architecture, release selection, the player, the box and the decisions
behind them. [AGENTS.md](AGENTS.md) maps the code.

## AI disclosure

Anthropic's Claude was used for various tasks on this project, including writing and reviewing code, tests and
documentation. All changes were directed and reviewed by the author.
