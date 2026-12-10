# Architecture

## The box

Everything runs on one small Linux PC next to the TV: any x86-64 machine with hardware video decoding that Ubuntu
supports. HDMI goes to the TV, directly or through an AV receiver. A Bluetooth game controller is the remote; a
keyboard and mouse work too. `deploy/setup-box.sh` assumes a fresh Ubuntu install with a user named `kiosk`.

```
                 Linux box (user "kiosk")
 +-----------------------------------------------------------------+
 |  systemd: kiosk@tty1.service -> sway                            |
 |     sway config: restart loop -> java nzbcast.tv.MainKt     |
 |                                                                 |
 |  +----------------------+   HTTP :8700   +-------------------+  |
 |  | TV app (Compose)     | -------------> | Server (Ktor)     |  |
 |  |  - evdev controller  |                |  - TMDB, OMDb     |  |
 |  |  - starts mpv        | <------------- |  - Newznab        |  |
 |  |  - starts Moonlight  |  JSON          |  - Usenet (NNTP)  |  |
 |  +----------+-----------+                |  - SQLite library |  |
 |             | IPC socket                 +---------+---------+  |
 |             v                                      ^            |
 |  +----------------------+   GET /stream/{id}       |            |
 |  | mpv + Lua controls   | -------------------------+            |
 |  +----------------------+   (byte ranges, loopback)             |
 |                                                                 |
 |  systemd --user: nzbcast-server.service, wayvnc.service     |
 +-----------------------------------------------------------------+
        |                  |                     |
   TMDB / OMDb         Newznab indexer      Usenet provider (NNTP over TLS)
```

The server and the TV app are separate programs on purpose. The server holds the keys and the user's library,
and serves any client on the LAN: the TV app, the settings form in a browser, and the phone remote page. The TV
app holds no secrets.

## Modules

- `shared`: the JSON contract between the two programs: `TitleSummary`, `TitleDetail`, `PlayTarget`,
  `PlayRequest`, `PlayResult`, `Source`, `ResumePoint`, `WatchProgress`, `ProgressReport` and friends.
- `server`: packages `catalog`, `sources`, `playback`, `usenet`, `library`, `remote`, `settings`. See [Server](Server.md).
- `tv`: one package per screen (`home`, `search`, `detail`, `sources`, `games`, `settings`, `pairing`), plus
  `nav`, `input`, `player`, `moonlight`, `data` and `ui`. See [TV App](TV-App.md).

## From Play to picture

1. **Search ahead.** When a title's page opens (for its Resume target, or a movie), and when focus rests on an
   episode card, the TV app waits one second and asks the server for that target's releases (`POST /sources`). The server caches the indexer's answer for ten
   minutes, so pressing Play skips a two-second indexer search.
2. **Play.** The TV app sends `POST /play` with a `PlayRequest`: the target, and optionally a source picked by
   hand, a preferred source (the release a resume point was saved on), or a source that just failed.
3. **Rank.** `SourceService` searches the indexer, drops releases in the wrong language, and ranks the rest (see
   [Release Selection](Release-Selection.md)).
4. **Race.** `PlaybackService` tries up to three releases at once. Each attempt downloads the NZB and asks
   `UsenetClient` to open it: a health check samples 20 articles with `STAT`, then the file layout is read
   (one plain video, or RAR volumes storing the video uncompressed). The first release that opens plays; a
   better-ranked one still opening gets ten more seconds to catch up.
5. **Stream.** The answer is `http://127.0.0.1:8700/stream/{id}`. mpv requests byte ranges from it; the server
   maps each range to Usenet articles, downloads them eight ahead, decodes yEnc, and writes the bytes out. See
   [Direct Streaming](Direct-Streaming.md).
6. **Play and report.** The TV app starts mpv, then asks it for its position every five seconds over the inter-process communication (IPC)
   socket and sends `POST /progress`. If the picture stands still, unpaused, for 30 seconds, the TV app quits
   mpv, marks that release failed, and plays the next one from the same spot.
7. **Finish.** When mpv exits, the final position is saved. Past 90% of the runtime counts as watched. If the
   viewer chose Next episode in the player, the next episode plays.

## Where state lives

| State | Where | Why there |
|---|---|---|
| Keys, indexer, Usenet account, languages | `~/.config/nzbcast/server.env` | Read once at server start; the settings form rewrites it |
| My List, progress, hidden Continue items, failed releases | `~/.local/share/nzbcast/library.db` (SQLite) | Survives restarts; one file to back up |
| Colour theme | `~/.config/nzbcast/tv.properties` | How the TV looks is the TV's business, not the server's |
| Recent searches, per-title audio and subtitle choice | JDK user preferences | Small, per-box, no schema |
| Moonlight pairing and stream quality | Moonlight's own `Moonlight.conf` | Moonlight owns it; the TV app edits only quality keys while Moonlight is closed |
| Open streams | Server memory | A stream id is only good while the server runs |
