# TV App

A fullscreen Compose Desktop application, using Material 3, built for a TV across the room and a game controller in
hand. Source: `tv/src/main/kotlin/nzbcast/tv`.

## Structure

- `Main.kt` wires everything by hand. There is no dependency injection framework: the app is small, and plain
  constructors keep the wiring readable in one place.
- One package per screen: `home`, `search`, `detail`, `sources`, `games`, `settings`, `pairing`. Each has a
  `*Route` (collects state, connects callbacks), a `*Screen` (stateless Compose UI with an inline `@Preview`) and,
  where it loads data, a `*ViewModel` with a sealed `*UiState`.
- View models are plain classes. Each takes a `CoroutineScope` from `rememberViewModelScope()`, which is cancelled
  when the screen leaves composition.
- `data/ServerApi.kt` is the Ktor client for the server. Its base address comes from `NZBCAST_SERVER`, and is
  `http://localhost:8700` by default.
- Shared components live in `ui/`: `TvButton`, `TvRow`, `SnappingRows`, the focus ring, image loading, the
  spinner, `TitleHeading` and the theme.

### Why view models run on Swing's event thread

`rememberViewModelScope()` runs on `Dispatchers.Main`, which in Compose Desktop is Swing's event thread, rather
than on the composition's own frame dispatcher. View models start work in `init`, while their screen is being
composed. A coroutine dispatched to the frame dispatcher during its flush crashed it with a
`ConcurrentModificationException` in `FlushCoroutineDispatcher`, which stopped all drawing.

## Navigation

- `Navigator` is the back stack. It keeps each screen's saveable state (scroll position, last focused item) while
  the screen is under another, so Back returns to the same poster. A popped screen's state is cleared.
- `AppNavHost` crossfades between screens. Elements marked with `sharedBetweenScreens` (a title's backdrop, name and
  facts) move from their place on the old screen to their place on the new one, so opening a title from Home morphs
  its backdrop into the page behind it.
- The **side menu** (Search, Home, Games, and Settings at the bottom) sits as a column of icons at the left edge
  of every section. It never takes focus. Left at the start of a row, or Back, opens it; Main then steps its
  highlight with the controller while focus stays on the item the viewer left, so closing returns there.
- The app opens on Home. A server that is unreachable counts as configured, so Home shows the error and Retry;
  a server that reports `unconfigured` opens Settings first.

## Input

### Controller

`GamepadReader` reads every connected gamepad straight from Linux evdev (the kernel's event device interface,
`/dev/input/event*`) through the [linux-gamepad-kotlin](https://github.com/carterhudson/linux-gamepad-kotlin)
library. The library matches the kernel's standard gamepad codes (`BTN_SOUTH`, the hat or `BTN_DPAD_*`)
rather than device names, which covers DualSense, DualShock, Xbox, Switch Pro and 8BitDo controllers.

Buttons are named by position, so they mean the same on every controller:

| Button | PlayStation | Xbox | Does |
|---|---|---|---|
| `CONFIRM` (south) | Cross | A | Select |
| `CONFIRM_HELD` | Cross, held | A, held | Detail: mark the focused movie or episode watched or unwatched |
| `BACK` (east) | Circle | B | Back; opens the side menu at a section's top level |
| `NORTH` | Triangle | Y | Search: space |
| `NORTH_HELD` | Triangle, held | Y, held | Home: remove from Continue watching. Search: delete a letter |
| `WEST` | Square | X | Detail: open Sources. Search: delete a letter |

- Gamepads get no kernel key repeat, so a held direction repeats in the app: once after 400 ms, then every
  110 ms, until any release.
- Cross and Triangle are taps, sent on release, so the same buttons can also be held.
- Focus moves by synthesizing Compose focus moves; Cross sends a synthetic Enter, which Compose clickables treat
  as a click.
- A soft 30 ms tick plays when focus actually moves, synthesized in code so the app ships no sound files. Pushing
  against an edge stays silent.
- While mpv is in front, the app keeps reading the controller and forwards presses to mpv (see [Player](Player.md)).
  While Moonlight is in front, the app stops reading so Moonlight has the controller to itself.

### Keyboard and mouse

Arrow keys move, Space is Cross (hold it for a held Cross), Escape is Back, and Delete or Backspace is a held
Triangle. Enter clicks as usual. A right click goes back, at the box or over a remote screen viewer.

### Pairing controllers

On a box that has never paired a controller, the app scans for one in pairing mode from any screen, with a
pulsing Bluetooth badge in the corner, and pairs the first it finds with no button press. A paired controller
reconnects by itself when woken. Settings, Controllers pairs more and forgets one, behind a confirm dialog whose
focus starts on Cancel. Pairing goes through BlueZ's `bluetoothctl`; BlueZ is Linux's Bluetooth stack.

## Layout

- **Density.** `TvDensity` lays every screen out 960 dp (density-independent pixels) wide, as Android TV does,
  whatever the pixel count. A 1080p screen gets a density of 2, a 4K one 4. The compositor reports a scale of 1,
  which would otherwise make 1 dp one physical pixel.
- **Margins.** Every screen keeps a 48 dp margin, the overscan-safe area. Rows reach past it to the screen edges,
  so posters scroll off the edge instead of being cut at the margin.
- **Snapping.** `SnappingRows` scrolls a whole row at a time: the focused row's top sits at the top, so nothing is
  cut in half there, and the next row peeks in below, fading into the background.

## Screens

- **Home.** A hero header shows the focused title's backdrop, logo, facts and two lines of synopsis, loaded after
  focus rests on a poster for 300 ms. Below it: Continue watching (episode stills with a progress bar; choosing one
  plays at once), My List, Trending movies, Trending TV and Popular anime.
- **Search.** An on-screen keyboard, results as they are typed, recent searches, and a QR code
  that opens the phone remote page.
- **Detail.** A full-bleed backdrop, the title's logo (or its name when it has none), facts (year, length, critics
  and audience scores) and an expandable synopsis. The buttons lead with Resume (or Play for a movie), then
  Start over, My List and Sources. Shows add season tabs (the selected one says how many episodes are watched)
  and episode cards with a watched badge; the focused episode shows its runtime and summary. "More like this"
  ends the page.
- **Sources.** The ranked releases of one movie or episode, to pick by hand.
- **Games.** See [Games](Games.md).
- **Settings.** A category list on the left and one page at a time: Controllers, Audio (stereo, 5.1 or 7.1 over
  HDMI, set as the PipeWire profile), Appearance (the colour theme) and
  Server (a QR code for the server's settings form).

## Theming and type

- Four palettes: Canopy (the default), Ember, Tide and Dusk. Each has five colours: background, a raised surface,
  one accent kept for focus and progress, and two inks. Screens use the role names in `AppColors`, never
  literal colours. Changing the theme fades every colour to its new value, and the player controls follow it.
- The choice is stored on the box in `~/.config/nzbcast/tv.properties`: how the TV looks is not the server's
  business.
- Type is Inter throughout: plain, open shapes that stay legible from the couch, and a zero without a slash.
  Display and headline styles are bold; title, body and label styles are regular.
- Loading shows an accent-coloured spinner rather than words.

## Motion

- Screens crossfade in 250 ms; parts that are not shared move in 350 ms.
- A focused poster grows slightly inside an accent ring with a gap of background around the art.
- The Home backdrop crossfades slowly when focus moves: the screen's one piece of motion the viewer did not ask
  for.
- Title logos keep their space empty while loading and fade in, so the plain name never flashes first.
- Things that appear or change size animate in and out rather than jumping.

## Design review renders

`./gradlew :tv:renderScreens` renders every screen with live data from a server to PNG
images in `tv/build/screens`. Set `NZBCAST_SERVER` to point at a running server. The renders are for
reviewing layout without a TV.
