# Player

Video plays in mpv, a separate process started over the TV app. The on-screen controls are NzbCast's own Lua
script inside mpv, not Compose. Source: `tv/.../player`, `tv/.../AppLauncher.kt` and `deploy/mpv`.

## Why mpv

mpv plays nearly any container, video codec and audio format (Matroska Video (MKV), High Efficiency Video
Coding (HEVC), Digital Theater Systems (DTS), Dolby TrueHD), uses hardware decoding (`hwdec=auto`), and passes surround
sound to the receiver (`--audio-channels=auto`). It streams from an HTTP address
with byte ranges, which is exactly what the server offers. It is scriptable in Lua and controllable over a JSON inter-process communication (IPC) socket. Playing in-process from the JVM would have meant writing much of that again.

## Launching

`AppLauncher.launchPlayer()` starts mpv with:

- `--fs`, `--audio-channels=auto`;
- `--input-ipc-server=$XDG_RUNTIME_DIR/nzbcast-mpv.sock`, the control socket;
- `--force-media-title`, for example `Show · S01E08`;
- `--start`, either a time or a percentage of the file (see resuming below);
- `--script-opts` for the controls: whether a next episode exists, and the current theme's colours;
- language options: preferred audio and subtitle tracks (see [Release Selection](Release-Selection.md)).

`deploy/mpv/mpv.conf` turns off mpv's own controls (`osc=no`, `osd-bar=no`), turns on hardware decoding, and shows
only forced subtitles unless asked. `deploy/mpv/input.conf` maps the keyboard.

## Driving mpv

Ubuntu's mpv has no Simple DirectMedia Layer (SDL) gamepad support, so the TV app keeps reading the controller
while mpv is in front. `MpvRemote` forwards each press over the IPC socket, through the
[mpv-ipc-kotlin](https://github.com/carterhudson/mpv-ipc-kotlin) library:

```
script-message-to nzbcast_osd press <CONFIRM|BACK|UP|DOWN|LEFT|RIGHT|NORTH|WEST>
```

Every five seconds the app asks mpv for its position, pause state and track choice, and reports progress to the
server, so a crash or power cut loses only seconds.

**Stalls.** If the position stands still while unpaused for 30 seconds, the stream counts as dead. The app quits
mpv, marks the release failed, and plays the next release from the same spot.

## The controls (`nzbcast_osd`)

`deploy/mpv/scripts/nzbcast_osd/` replaced the uosc controls with ones built for a controller and the app's
look. They draw with mpv's Advanced SubStation Alpha (ASS) overlay, in Inter, in the theme's colours.

| State | Shows |
|---|---|
| hidden | Video only |
| controls | Title, timeline with elapsed time and the clock time playback will end, and buttons |
| tracks | The Audio and subtitles panel |
| up_next | A countdown card to the next episode |

- **Scrub previews.** Opening a stream costs about four seconds, since the release's header and index come over
  Usenet. A second, hidden mpv opens the same stream once and then only seeks (about half a second each), writing
  one small raw frame per seek. The visible mpv shows that frame above the timeline, and keeps showing previews
  while a direction is held.
- **Next episode.** When the credits start (the first chapter in the second half named like credits, otherwise
  30 seconds before the end), a card counts down ten seconds to the next episode. Back dismisses it and lets the
  credits play out. The button appears only when the show has a next episode. Choosing it exits mpv with code 4,
  which tells the app to play the next episode.
- `render.sh` in `deploy/mpv-render` renders the controls to PNG images headlessly, for design review on the box.

## Resuming

A resume point stores the position, the release it was saved on and that release's duration.

- The app starts ten seconds early, so a small offset between releases lands before the spot.
- On the same release, it starts at the saved time.
- On a different release, it starts at the saved fraction of the runtime. Lengths differ between releases: Phase Alternating Line (PAL)
  speed-up runs about 4% short, and intros and logos vary.

For shows, Continue follows the furthest episode watched, not the one played last (see [Server](Server.md)).

## After playback

When mpv exits, the app sends the final position. Past 90% counts as watched. If the viewer chose Next episode,
the app plays the episode after the one that ended: the next in its season, else the first episode of the next
season. The audio and subtitle languages playing at the end are stored for the title, so the next episode starts
with them.
