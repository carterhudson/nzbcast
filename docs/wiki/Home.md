# NzbCast

NzbCast is a self-hosted living-room streamer. One small Linux box under the TV runs two programs:

- a **Ktor server** that looks titles up on The Movie Database (TMDB), finds releases on a Newznab indexer, and streams the chosen
  release straight from a Usenet provider, with nothing stored on disk;
- a **fullscreen Compose Desktop app**, driven by a game controller, that browses titles and plays them in mpv.
  It also launches Moonlight to stream games from a gaming PC.

The user brings their own TMDB key, indexer and Usenet provider. NzbCast ships none of them.

## Pages

| Page | What it covers |
|---|---|
| [Architecture](Architecture.md) | The box, the two programs, and how a press of Play becomes a picture |
| [Server](Server.md) | Routes, settings, the library database, the phone remote |
| [Direct Streaming](Direct-Streaming.md) | NZB files, Network News Transfer Protocol (NNTP), yEnc and RAR: how bytes come off Usenet and into mpv |
| [Release Selection](Release-Selection.md) | Ranking, languages, anime, racing releases, remembering failures |
| [TV App](TV-App.md) | Structure, navigation, input, layout, theming and motion |
| [Player](Player.md) | mpv, its inter-process communication (IPC) socket, the Lua controls, resume and next episode |
| [Games](Games.md) | Moonlight: picking a game, tuning quality, quitting a session |
| [Box and Deployment](Box-and-Deployment.md) | Ubuntu, the sway kiosk, systemd units, audio, deploys |
| [Decision Log](Decision-Log.md) | Every significant decision, with its context and trade-offs |

## Repository map

| Module | What it is | Entry point |
|---|---|---|
| `shared` | `@Serializable` models used by both programs (`nzbcast.shared`) | none |
| `server` | Ktor coroutine-based I/O (CIO) server on port 8700, Koin DI, Exposed and SQLite | `nzbcast.server.MainKt` |
| `tv` | Compose Desktop (Material 3) TV app | `nzbcast.tv.MainKt` |
| `deploy` | systemd units, sway and mpv configuration, the player controls script, audio rules | `deploy.sh`, `deploy/setup-box.sh` |

Kotlin 2.5 on JVM 17. Versions live in `gradle/libs.versions.toml`. `AGENTS.md` in the repository is the short
guide for working on the code; this wiki holds the longer story.
