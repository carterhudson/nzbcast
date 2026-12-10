# NzbCast

Streams movies and TV from Usenet to your TV without downloading them first. It runs on a Linux box: a server finds
and streams releases, and a fullscreen TV app plays them in mpv, controlled with a game controller. Any browser on
the network can use it too.

- **Server** (`server`): a Ktor server on port 8700. It searches a Newznab indexer, ranks the releases and streams
  the best one from your Usenet provider. It tries several releases at once and moves on when one is dead. Titles,
  artwork and recommendations come from TMDB (The Movie Database).
- **TV app** (`tv`): a fullscreen Compose Desktop app. Browse, search, Continue watching and My List; it plays in mpv
  and also launches Moonlight for game streaming.
- **Browser app** (`web`): the same screens in a browser, at http://nzbcast.local. The server remuxes or transcodes
  video the browser can't play as is.
- **Phone remote**: a page for typing or dictating a search from your phone.

Four libraries live in their own repos:

- [usenet-kotlin](https://github.com/carterhudson/usenet-kotlin): streams files from Usenet.
- [linux-gamepad-kotlin](https://github.com/carterhudson/linux-gamepad-kotlin): reads the controller through Linux
  evdev.
- [mpv-ipc-kotlin](https://github.com/carterhudson/mpv-ipc-kotlin): controls mpv over its IPC (inter-process
  communication) socket.
- [gamestream-kotlin](https://github.com/carterhudson/gamestream-kotlin): asks the gaming PC what is running and quits
  it.

## Requirements

- A Usenet provider and a Newznab indexer (an API URL and key). Block accounts on other providers are optional.
- A TMDB API read access token. An OMDb (Open Movie Database) key is optional and adds Rotten Tomatoes scores.
- A PC running Ubuntu. Plugged into the TV it runs the TV app; anywhere else on the network it runs only the server
  and the browser app. The installer installs everything else.
- To build it yourself: JDK 17 or newer.

## Install

1. Install Ubuntu.
2. Run:

   ```bash
   curl -fsSL https://github.com/carterhudson/nzbcast/releases/latest/download/install.sh | sudo bash
   ```

   It asks whether to set up a TV box (the TV app, controller and Moonlight) or only the server. To skip the
   question, use `sudo bash -s -- --kiosk` or `sudo bash -s -- --server-only`. It names the machine `nzbcast` on
   your network (set `NZBCAST_HOSTNAME` for another name), so the browser app is at http://nzbcast.local.

   Run it again to update. Settings, watch progress and My List are kept. To remove NzbCast, run `uninstall.sh`
   from the same release; `--purge` also deletes settings and the library.
3. Fill in the settings at http://nzbcast.local/settings. Until you do, the TV opens on its Settings screen.

The settings form writes `~/.config/nzbcast/server.env` (`/etc/nzbcast/server.env` for a server-only install). You
can also edit it by hand:

```bash
TMDB_READ_TOKEN=...
NEWZNAB_URL=https://indexer.example/api
NEWZNAB_API_KEY=...
USENET_HOST=news.example.com
USENET_PORT=563            # optional, default 563
USENET_USER=...
USENET_PASS=...
USENET_CONNECTIONS=20      # optional, default 20
USENET_BLOCK_1_HOST=...    # optional block account, asked for articles the provider is missing; also _PORT,
                           # _USER, _PASS and _CONNECTIONS. Number more of them _2, _3 and so on.
OMDB_API_KEY=...           # optional
NZBCAST_LANGUAGE=en        # optional, preferred audio language
```

Watch progress, My List and failed releases are stored in `~/.local/share/nzbcast/library.db`
(`/var/lib/nzbcast` for a server-only install).

## Run on a computer

```bash
./gradlew :server:run      # set the variables above in the environment first
./gradlew :tv:run          # NZBCAST_SERVER points at a server, default http://localhost:8700
```

Without a controller, use the keyboard: arrows move, Enter selects, Escape or right click goes back. In the browser,
the mouse wheel also moves between rows and S shows the releases for the selected title.

## Documentation

The [wiki](https://github.com/carterhudson/nzbcast/wiki) covers the architecture, release selection, the player, the
box and the decisions behind them. [AGENTS.md](AGENTS.md) maps the code.

## AI disclosure

Anthropic's Claude was used for various tasks on this project, including writing and reviewing code, tests and
documentation. All changes were directed and reviewed by the author.
