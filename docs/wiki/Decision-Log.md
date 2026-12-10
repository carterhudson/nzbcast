# Decision Log

Each entry records a decision in the style of an Architecture Decision Record (ADR): the context that forced a
choice, what was decided, the alternatives weighed, and what follows from it. Entries are grouped by area and dated
by the commit that made the decision. A superseded decision stays here with a pointer to the one that replaced it.

**Status values:** *Accepted* (in force), *Superseded* (replaced by a later entry).

**Sources.** Entries from 2026-12-08 on were written while the decisions were made. Earlier rationale is
reconstructed from the code, its comments and the commit history; where an alternative is named for those, it is
the obvious one, not necessarily one that was tried.

---

## Foundations

### D1. A play-time streamer, not a media library

*Accepted, 2026-12-06.*

**Context.** The setup that came before NzbCast was library-centric: a media server (Plex) that plays only
files in its library folders, Sonarr and Radarr to fetch and import episodes and movies, NzbDAV to expose Usenet
releases over WebDAV (Web Distributed Authoring and Versioning), an rclone Filesystem in Userspace (FUSE) mount to
turn that WebDAV share into a folder, symlinks into the library, and a watchdog script to repair stuck imports,
stale symlinks and missed episodes. It ran in Docker inside a virtual machine (Colima) on a Mac. Most of its
moving parts existed only to make a stream look like a file on disk.

**Decision.** Build a player that chooses a release when Play is pressed and streams it over HTTP. There is no library folder, no import step and no file on disk.

**Consequences.** No mount, symlinks, imports or repair jobs. Nothing is stored ahead of time, so a title can be
played the moment it is found. Every play depends on the indexer and provider being reachable, and the first
frame takes a few seconds while a release is checked and opened.

### D2. Two programs on one box: a server and a TV app

*Accepted, 2026-12-06.*

**Context.** The TV needs a controller-driven fullscreen interface; the keys, indexer access, streaming and the
user's library need a long-running service that browsers and phones can also reach.

**Decision.** A Ktor server and a Compose Desktop TV app, as separate processes on the same box, talking JSON over HTTP. A `shared` module holds the models both sides serialize.

**Alternatives.** One process: simpler deployment, but the settings form and phone remote would live inside the UI process, and a UI crash would end streams.

**Consequences.** The TV app holds no secrets. The server restarts independently (for example after saving
settings). Another client, on another device, could use the same server later.

### D3. Kotlin on both sides

*Accepted, 2026-12-06.*

**Decision.** Kotlin everywhere: Ktor and Exposed on the server, Compose Multiplatform for desktop on the TV, one
`shared` module of `@Serializable` models.

**Consequences.** The contract between the programs is compiled, not hand-maintained in two languages. The TV app
runs on the JVM, which costs memory and start-up time compared with a native app, and limits
it to platforms Compose Desktop supports.

### D4. A Linux PC with a Compose UI, rather than an Android TV app or Kodi

*Accepted, 2026-12-06.*

**Decision.** A Linux PC under the TV, running the Compose Desktop app fullscreen.

**Alternatives.** An Android TV app, or a Kodi add-on.

**Consequences.** Full control of playback (mpv), input (raw evdev), audio routing (PipeWire) and game streaming
(Moonlight) on one machine, and one place to deploy. It needs a PC per TV; a TV with only a streaming stick, such
as an Apple TV, is not served yet.

### D5. Server configuration from an environment file, edited through a web form

*Accepted, 2026-12-06.*

**Decision.** Every setting is an environment variable, read once at start-up from `server.env`. Missing values
do not stop the server; it reports `unconfigured` and serves a form. Saving rewrites the file and exits, and
systemd restarts the server with the new values. The TV app shows a QR code for the form, so it
is filled in on a phone.

**Alternatives.** A settings table in SQLite, or settings screens on the TV. Typing API keys with a controller is painful, and an environment file keeps secrets in one
permission-protected place that systemd already knows how to load.

**Consequences.** No hot reload: a change restarts the server, which takes a few seconds. The form never sends
secrets back to the browser. `POST` requests must come from the server's own pages (an `Origin` that matches
`Host`), so another website cannot change settings from a browser on the LAN.

---

## Streaming

### D6. Stream straight from Usenet, without a download client

*Accepted, 2026-12-07. Supersedes playing through NzbDAV (2026-12-06).*

**Context.** The first version handed each release to NzbDAV, which fetched it, exposed it over WebDAV, and was
polled until ready. It added a service to run, a job queue to clean up (lost and timed-out attempts left jobs
behind), and seconds of polling to every play.

**Decision.** The server speaks Network News Transfer Protocol (NNTP) itself: it parses the release's NZB;
checks articles with `STAT`, fetches them with
`BODY`, decodes yEnc, reads RAR volume headers to find a stored video, and serves byte ranges to
mpv with eight articles read ahead. See [Direct Streaming](Direct-Streaming.md).

**Consequences.** One fewer service, faster starts, and a health check that rejects a dead release in about a
second. Releases that compress or encrypt their RAR volumes cannot stream.

### D7. Remove the NzbDAV fallback

*Accepted, 2026-12-09.*

**Context.** After D6, NzbDAV remained as a fallback for releases direct streaming refused. Each fallback was
logged with its reason. Over two weeks of use it handled one release, whose RAR volumes were short of the video's
size: an incomplete release NzbDAV could not play either. Of the refusal reasons (no video or RAR names, compressed
RAR, encrypted RAR, data past a volume's end, volumes short of the size), only obfuscated file names were ones
NzbDAV could sometimes recover, using Parity Archive version 2 (PAR2) files.

**Decision.** Remove NzbDAV, its four settings and its client. Every refusal now marks the release dead, and the
next release is tried at once. The Usenet provider becomes a required setting.

**Consequences.** One fewer service to run and configure. Releases with obfuscated names are skipped; the next
release usually has normal names.

### D8. Race releases against a time budget

*Accepted, 2026-12-06, refined 2026-12-07. Supersedes "five tries".*

**Context.** Trying releases one at a time, at most five, gave up while working releases could sit further down
the list. Dead releases fail in seconds, so a fixed count wastes little time but finds little.

**Decision.** Try three releases at once in rank order, starting the next as each fails, for up to three minutes.
When a lower-ranked release opens first, better-ranked ones still opening get ten seconds to catch up.

**Consequences.** Usually plays within a few seconds even when the top releases are dead. Uses three times the
indexer and provider requests while racing. The ten-second grace trades a little start-up time for a better
release.

### D9. Mark a release failed only when it can never play, and remember it

*Accepted, 2026-12-06; stored across restarts 2026-12-07.*

**Decision.** Only a definite failure (missing articles, unstreamable packing, a stall during playback) marks a
release failed. A timeout or an unreachable indexer or provider does not. Failures are stored by the indexer's
guid (globally unique identifier) in SQLite.

**Consequences.** A flaky network never poisons good releases. Failed releases rank last but remain pickable by
hand on the Sources screen.

### D10. Rank 1080p first

*Accepted, 2026-12-06.*

**Decision.** Among releases in the right language: 1080p, then 2160p (4K), then 720p, then unknown; newest first
within each.

**Consequences.** 1080p streams reliably and is widely available; 4K releases are several times larger and need
more provider bandwidth. Newer posts have had less time to lose articles to takedowns.

### D11. Search ahead of Play

*Accepted, 2026-12-07.*

**Decision.** When a title opens, or focus rests on an episode for a second, the TV app asks for that target's
releases. The server caches indexer results for ten minutes.

**Consequences.** Pressing Play skips a two-second indexer search. The cache is never pruned; it holds one entry
per title or episode looked at, which stays small for a household.

### D12. Switch releases when a stream stalls

*Accepted, 2026-12-07.*

**Decision.** If mpv's position stands still, unpaused, for 30 seconds, the TV app quits it, reports the release
as failed, and plays the next one from the same spot.

**Consequences.** A release that loses articles mid-file recovers without the viewer doing anything. A genuinely
slow network can also trigger a switch.

### D13. No transcoding

*Accepted, 2026-12-06.*

**Decision.** The server serves the original file's bytes; the player decodes them.

**Consequences.** Almost no CPU load on the server and no quality loss. Every client must
decode the original codecs, which rules out browsers and Apple's own player for most releases (Matroska
Video (MKV) containers, Digital Theater Systems (DTS) audio).

---

## Library and resume

### D14. Continue follows the furthest episode watched

*Accepted, 2026-12-08.*

**Context.** Continue used to offer the episode played last. Replaying an earlier episode (to test, or to rewatch a
scene) pulled a show back to that episode.

**Decision.** For shows, Continue offers the episode after the furthest one watched. An unfinished episode is
resumed only when it comes after the furthest watched one. Past 90% of the runtime counts as watched.

**Consequences.** Rewatching never loses one's place. Watching out of order beyond the furthest episode still
resumes correctly.

### D15. Resume by fraction on a different release

*Accepted, 2026-12-07.*

**Decision.** A resume point records its release and duration. The same release resumes at the saved time; another
release resumes at the saved fraction of the runtime. Both start ten seconds early.

**Consequences.** Phase Alternating Line (PAL) speed-up (about 4% shorter) and different intros no longer land the
viewer minutes away from where they stopped.

---

## TV app

### D16. Read controllers from evdev

*Accepted, 2026-12-06.*

**Context.** The JVM has no built-in gamepad support, and Ubuntu's mpv build has no Simple DirectMedia Layer (SDL)
gamepad support.

**Decision.** Read `/dev/input/event*` directly, matching the kernel's standard gamepad codes, and synthesize
focus moves and Enter in Compose. Hold gestures, repeats and the keyboard are layered on top. While mpv plays, the
app forwards presses to it over inter-process communication (IPC).

**Consequences.** Works with most controllers without per-device mapping and needs no native library. The kiosk
user must be in the `input` group.

### D17. Lay out at 960 dp wide

*Accepted, 2026-12-06.*

**Decision.** Set Compose's density from the window width so every screen is 960 dp (density-independent pixels)
wide, as on Android TV.

**Consequences.** The UI reads the same at 1080p and 4K; design sizes are in TV units. Image sizes in dp must
account for densities of 2 to 4.

### D18. Run view-model work on Swing's event thread

*Accepted, 2026-12-07.*

**Context.** View models start work in `init`, during composition. A coroutine dispatched to Compose's frame
dispatcher during its flush crashed it (`ConcurrentModificationException` in `FlushCoroutineDispatcher`) and
stopped all drawing.

**Decision.** View-model scopes use `Dispatchers.Main`, Swing's event thread.

**Consequences.** No more frozen screens. Blocking work must still move to an injected IO
dispatcher.

### D19. Wire the TV app by hand; Koin only in the server

*Accepted, 2026-12-06.*

**Decision.** `Main.kt` constructs the TV app's objects directly; view models are plain classes created in each
route.

**Consequences.** No DI framework in the UI, and all wiring is readable in one file. The
server, with more services and routes, uses Koin.

### D20. A side menu that never takes focus

*Accepted, 2026-12-08. Supersedes a launcher screen (2026-12-07) and a top bar.*

**Decision.** Sections (Search, Home, Games, Settings) sit as icons down the left edge. Left at a row's start, or
Back, opens the menu; the app steps its highlight with the controller while focus stays on the item underneath.

**Consequences.** Closing the menu returns exactly where the viewer was. Moving between sections takes two
presses from anywhere.

### D21. Themes belong to the TV, not the server

*Accepted, 2026-12-08.*

**Decision.** Four palettes of five role colours (background, raised, accent, two inks), chosen in Settings and
stored in `tv.properties` on the box. The player controls receive the same colours when mpv starts.

**Consequences.** Screens use role names, never literal colours. Two TVs on one server could look different.

### D22. Inter for all type

*Accepted, 2026-12-08. Supersedes Fraunces (headings) and then Atkinson Hyperlegible.*

**Context.** The first redesign set headings in Fraunces, a display serif, and soon replaced it with Atkinson
Hyperlegible. Atkinson read well, but its slashed zero did not fit the look.

**Decision.** Inter for the app and the player controls: open shapes legible from across a room, and a plain zero.
Shipped with its SIL Open Font License (OFL) text.

### D23. Title logos from The Movie Database (TMDB)

*Accepted, 2026-12-08.*

**Decision.** Detail pages and the Home header show TMDB's title logo, English or
language-free, fetched in the same request as the detail. SVG logos are requested as
PNG, which Skia can decode. The logo's space stays empty while it loads and the logo
fades in; the plain name shows only when there is no logo.

**Consequences.** Pages look like a streaming service's. A logo must fit a fixed box, sized for density 2 to 4.

---

## Player

### D24. mpv as a separate process

*Accepted, 2026-12-06.*

**Decision.** Launch mpv fullscreen over the app and drive it over its JSON IPC socket.

**Alternatives.** An embedded player in the JVM (VideoLAN Client (VLC) bindings, or a custom FFmpeg pipeline):
more code, weaker hardware decoding and audio passthrough.

**Consequences.** Excellent format and passthrough support for free. The app polls mpv every five seconds for
position and track choice, and must hand the controller over (D16).

### D25. Our own player controls in Lua

*Accepted, 2026-12-07. Supersedes uosc.*

**Context.** uosc, a popular mpv controls script, is built for a mouse.

**Decision.** A Lua script, `nzbcast_osd`, with controller-first states (hidden, controls, tracks, up next),
scrub previews from a second hidden mpv, the clock time playback will end, and a next-episode countdown at the
credits.

**Consequences.** Full control of look and behaviour, matching the app's theme. The script must be maintained
alongside mpv's API.

---

## Games

### D26. Our own game grid over Moonlight's command line

*Accepted, 2026-12-08.*

**Context.** Moonlight's own menus are made for a monitor and a mouse, and look nothing like the app.

**Decision.** The Games screen lists the PC's apps with `moonlight list --csv` and starts them with `moonlight
stream`. Moonlight's menus are opened only to pair a PC, scaled up for the TV.

**Consequences.** One look across the app. Features Moonlight exposes only in its GUI
need work of our own (see D28).

### D27. Tune stream quality between sessions

*Accepted, 2026-12-07.*

**Decision.** After each session, read the dropped-frame and decode-time figures from Moonlight's log, and set
the next session's resolution and bitrate (see [Games](Games.md)). Written only while Moonlight is closed.

**Consequences.** Quality converges to what the network and decoder sustain, without settings screens.

### D28. Quit sessions over HTTPS with Moonlight's pairing certificate

*Accepted, 2026-12-09.*

**Context.** Ending a stream leaves the game running on the PC. Moonlight's menu offers Resume and Quit session,
but the command line cannot say what is running, and the PC's plain HTTP status page always reports nothing.

**Decision.** Ask the PC over HTTPS as Moonlight does, presenting the client certificate Moonlight
saved at pairing and trusting only the PC certificate it pinned. `serverinfo` gives the running app; `cancel`
quits it.

**Alternatives.** Remember the last game the app launched: ten lines, but wrong when the game is closed on the PC
or started from another device, and lost on restart.

**Consequences.** Exact parity with Moonlight's menu. The app reads Moonlight's private key from its settings file,
on the same box and under the same user.

---

## Box

### D29. Sway as the kiosk compositor

*Accepted, 2026-12-09. Supersedes cage.*

**Context.** cage, a single-app Wayland kiosk, shows the newest window and needs no configuration, but lacks the
pointer-constraints protocol. Moonlight could not capture the mouse, so the box's cursor showed over the PC's,
and mouse-look in shooters did not work.

**Decision.** Run sway, configured as a kiosk: no bar or borders, every window fullscreen, idle cursor hidden after
three seconds, and the TV app started in a restart loop.

**Alternatives.** A blank cursor theme under cage hid the cursor but left mouse-look broken. labwc also supports
pointer constraints but is clumsier to make fullscreen-only and has no idle-cursor hiding.

**Consequences.** Games capture the mouse properly. Sway's socket name can change between starts, so wayvnc takes
it from sway at start. Deploys must kill only the Java process, not the loop around it (fixed the same day after a
deploy left the screen empty).

### D30. Restart WirePlumber only when its rules change

*Accepted, 2026-12-07.*

**Decision.** `deploy.sh` restarts WirePlumber only if rsync reports a changed rule. A rule disables the
DualSense controller's audio device, which otherwise takes the sound when it connects.

**Consequences.** Deploys do not break a running Moonlight stream.

### D31. Publish the streaming code as a separate library

*Accepted, 2026-12-09.*

**Context.** Direct streaming (D6) is self-contained, well tested, and useful outside this project. It lived
inside the server's `usenet` package, mixed with the server's stream ids and HTTP route.

**Decision.** Move it to its own Apache 2.0 repository, `usenet-kotlin`, under `io.github.carterhudson`, as two
modules. `usenet-core` depends only on kotlinx.coroutines and exposes a small API: `UsenetClient(NntpServer)`,
`open(nzb)` returning a sealed `OpenResult` with a typed `DeadReason`, and `bytes(file, range)` returning a
`Flow<ByteArray>`. `usenet-ktor` adds the stream registry and the ranged `/stream/{id}` route, so users who do not
run Ktor never pull it in. Both modules use Kotlin's explicit API mode, so the protocol code stays `internal`. The
server includes the library as a Gradle composite build until it is on Maven Central.

**Alternatives.** One artifact with the Ktor route inside, which ties every user to Ktor's server and its version.
A `studio.slothware` namespace, which would outlive the domain if it lapsed. Keeping the code in the server, which
keeps it private and tangled with app concerns.

**Consequences.** Changes to streaming are made and tested in `usenet-kotlin`. NzbCast needs that repository
checked out beside it to build. NzbDAV, the inspiration, is credited in the library's README.
