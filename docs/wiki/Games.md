# Games

The Games section streams games from a gaming PC running Sunshine, an open-source game-streaming host, through
Moonlight, the open-source client for it. Moonlight runs as a Flatpak (a sandboxed Linux application package),
`com.moonlight_stream.Moonlight`. Source: `tv/.../games` and `tv/.../moonlight`.

## Our screen, Moonlight's command line

The TV app does not show Moonlight's own menus for everyday use. It draws its own grid of box art and drives
Moonlight through its CLI:

| Need | How |
|---|---|
| The paired PC's name | Read from Moonlight's settings file, `Moonlight.conf` (Qt's INI format) |
| The PC's games | `moonlight list <host> --csv`, parsed from CSV; hidden apps are left out. Box art comes from Moonlight's cache. |
| Start a game | `moonlight stream <host> <app>`: Moonlight streams fullscreen at once and exits when the session ends |
| Pair a PC | Moonlight's own menus, opened from a button when no PC is paired |

Moonlight reads the controller itself, so the TV app stops reading it until Moonlight exits. Moonlight's menus
are sized for a monitor, so the app sets `QT_SCALE_FACTOR` to the screen's width divided by 1920 (at least 1),
which makes them look on a 4K TV as they would on a 1080p screen.

## Running sessions: Resume and Quit session

Ending a stream (Start + Select + L1 + R1 on the controller) leaves the game running on the PC, as in Moonlight.
The Games screen then shows "<game> is running" with **Resume** and **Quit session**, matching Moonlight's own
menu, including for a game started from another device.

Only an authenticated request reveals which game is running: the PC's plain HTTP
status page always reports none. `PairedHost` therefore talks to the PC the way Moonlight does, through the
[gamestream-kotlin](https://github.com/carterhudson/gamestream-kotlin) library:

- over HTTPS, on port 47984, five below Sunshine's HTTP port;
- presenting the client certificate and private key Moonlight saved in `Moonlight.conf` when it paired;
- trusting only the PC certificate Moonlight pinned when it paired, and nothing else;
- `GET /serverinfo` returns `currentgame`, the running app's id, matched against the ids from `moonlight list`;
- `GET /cancel` quits the running app. Sunshine waits for the game to close before answering, so it gets 20
  seconds.

The app re-checks the running game when the screen loads and after each session.

## Tuning stream quality between sessions

Moonlight cannot change quality during a session, so `MoonlightTuner` tunes it between sessions:

- **Before a launch,** if no quality is set yet, it starts at the TV's own resolution, 60 frames a second, and
  three quarters of that resolution's bitrate cap.
- **After a session,** it reads the session's figures from Moonlight's log: the share of frames lost on the
  network, and the average time to decode a frame.

| Picture height | Bitrate cap, High Efficiency Video Coding (HEVC) at 60 fps (frames per second) |
|---|---|
| 720 | 15 Mbps (megabits per second) |
| 1080 | 30 Mbps |
| 1440 | 50 Mbps |
| 2160 | 80 Mbps |

The rules, checked in this order:

1. Decoding takes more than 80% of a frame's time: the decoder cannot keep up, so the resolution drops one step
   (or, at 720, the frame rate drops to 30).
2. More than 2% of frames lost on the network: the bitrate drops by a quarter, never below 5 Mbps.
3. Between 0.5% and 2% lost: no change.
4. A clean session: the bitrate rises 10% toward the resolution's cap. At the cap, the resolution steps up, but
   only if the next size fits the TV and decoding took under 40% of a frame's time, since the next size takes over
   twice the work. A new size starts at three quarters of its cap.

- The quality is written to `Moonlight.conf` only while Moonlight is closed, since Moonlight rewrites the file from
  memory as it exits. `autoadjustbitrate` is turned off, or Moonlight would recompute the bitrate when its settings
  page opens.
- A log with no session in it (only the app list was used) changes nothing.

## Mouse capture

Shooters need the mouse captured: hidden, locked to the window, and reporting relative motion. Moonlight asks the
compositor for this through the Wayland pointer-constraints and relative-pointer protocols. The kiosk runs sway
partly because cage, the first kiosk compositor, lacked pointer constraints, which left the box's own cursor on
screen over the PC's and made mouse-look unusable. See [Box and Deployment](Box-and-Deployment.md) and [Decision Log](Decision-Log.md).
