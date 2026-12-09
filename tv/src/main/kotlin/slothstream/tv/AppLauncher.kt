package slothstream.tv

import slothstream.tv.player.PlayerLanguages
import slothstream.tv.moonlight.GameApp
import slothstream.tv.ui.Palette
import slothstream.tv.ui.rgbHex
import slothstream.tv.moonlight.MoonlightTuner
import java.io.File
import kotlin.time.Duration
import slothstream.tv.player.PlaybackEnd
import slothstream.tv.player.languageArguments
import slothstream.tv.player.TrackChoice
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import slothstream.tv.player.PlaybackPosition
import slothstream.tv.player.StartPosition
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.withContext
import slothstream.tv.input.GamepadReader
import slothstream.tv.player.MpvRemote
import java.io.IOException
import java.awt.Toolkit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Starts full-screen apps on top of the TV app. Sway makes each new window fullscreen, so the TV app
 * comes back on its own when the launched app exits.
 */
private val POLL_INTERVAL = 5.seconds

/** mpv's exit code when the viewer picks Next episode in the controls (slothstream_osd). */
private const val NEXT_EPISODE_EXIT = 4

/** How long the picture may stand still, unpaused, before the stream counts as dead. */
private val STALL_LIMIT = 30.seconds

class AppLauncher(
    private val gamepad: GamepadReader,
    private val player: MpvRemote,
    /** The viewer's current palette, read at each launch so the player's controls match the app. */
    private val palette: () -> Palette,
    private val moonlightTuner: MoonlightTuner = MoonlightTuner(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val running = AtomicBoolean(false)

    /**
     * Moonlight reads the controller itself, so the app stops reading it until Moonlight exits. Its output goes to a
     * log the tuner reads afterwards to set the next session's quality. With a [game], Moonlight streams it straight
     * away and exits when the session ends; without one, it opens its own menus (for pairing a PC).
     */
    suspend fun launchMoonlight(game: GameApp? = null) {
        val screenHeight = Toolkit.getDefaultToolkit().screenSize.height
        moonlightTuner.beforeLaunch(screenHeight)
        launch(
            command = listOf(
                "flatpak",
                "run",
                // Moonlight's menus are sized for a monitor; on a 4K TV they are unreadable without scaling.
                "--env=QT_SCALE_FACTOR=${moonlightScale()}",
                "com.moonlight_stream.Moonlight",
            ) + game?.let { listOf("stream", it.host, it.name) }.orEmpty(),
            onStart = { gamepad.paused = true },
            onExit = { gamepad.paused = false },
            log = moonlightTuner.log,
        )
        moonlightTuner.afterSession(screenHeight)
    }

    /**
     * Plays [streamUrl] from [start] and returns how it ended: where it stopped, and whether the stream stalled. Each position polled along the way goes to [onProgress], so a crash or power cut loses only seconds.
     * The app keeps the controller and forwards presses to mpv over IPC (see MpvRemote).
     */
    suspend fun launchPlayer(
        streamUrl: String,
        title: String,
        start: StartPosition,
        anime: Boolean,
        languages: PlayerLanguages,
        savedTracks: TrackChoice?,
        hasNextEpisode: Boolean,
        onProgress: (PlaybackPosition) -> Unit,
        onTracks: (TrackChoice) -> Unit,
    ): PlaybackEnd = coroutineScope {
        var lastPosition: PlaybackPosition? = null
        var lastTracks: TrackChoice? = null
        var stalledFor = Duration.ZERO
        var stalled = false
        val poller = launch {
            while (true) {
                delay(POLL_INTERVAL)
                val position = player.position()
                // mpv never gives up on a stream that stops delivering (missing articles, a server restart): it
                // waits on its cache forever. Unpaused with the clock not moving long enough means it is stuck.
                val stuck = position != null &&
                    position.positionSeconds == lastPosition?.positionSeconds &&
                    player.isPaused() == false
                stalledFor = if (stuck) stalledFor + POLL_INTERVAL else Duration.ZERO
                position?.let {
                    lastPosition = it
                    onProgress(it)
                }
                player.tracks()?.let { lastTracks = it }
                if (stalledFor >= STALL_LIMIT) {
                    stalled = true
                    player.quit()
                }
            }
        }
        val exitCode = launch(
            command = listOf(
                "mpv",
                "--fs",
                "--audio-channels=auto", // pass surround through when the sink has it
                "--input-ipc-server=${player.socketPath}",
                "--force-media-title=$title",
                "--start=${start.mpvArgument()}",
                *languageArguments(
                    anime = anime,
                    languages = languages,
                    saved = savedTracks,
                ).toTypedArray(),
                "--script-opts=" + osdOptions(
                    palette = palette(),
                    hasNextEpisode = hasNextEpisode,
                ),
                streamUrl,
            ),
            onStart = { player.active = true },
            onExit = { player.active = false },
        )
        poller.cancel()
        lastTracks?.let(onTracks)
        PlaybackEnd(
            position = lastPosition,
            stalled = stalled,
            nextRequested = exitCode == NEXT_EPISODE_EXIT,
        )
    }

    /** Runs [command] until it exits and returns its exit code; null if it could not start or another app is up. */
    private suspend fun launch(
        command: List<String>,
        onStart: () -> Unit,
        onExit: () -> Unit,
        log: File? = null,
    ): Int? {
        if (!running.compareAndSet(false, true)) return null // another app is already in front
        onStart()
        return try {
            withContext(ioDispatcher) {
                val builder = ProcessBuilder(command).inheritIO()
                if (log != null) builder.redirectErrorStream(true).redirectOutput(log)
                builder.start().waitFor()
            }
        } catch (exception: IOException) {
            System.err.println("Could not start ${command.first()}: ${exception.message}")
            null
        } finally {
            onExit()
            running.set(false)
        }
    }
}

/** Scales Moonlight's menus to look as they would on a 1080p screen. */
private fun moonlightScale(): Double = (Toolkit.getDefaultToolkit().screenSize.width / 1920.0).coerceAtLeast(1.0)

/** The controls script's options: whether a next episode exists, and the app's colours. */
private fun osdOptions(palette: Palette, hasNextEpisode: Boolean): String = listOf(
    "next" to if (hasNextEpisode) "yes" else "no",
    "background" to palette.background.rgbHex(),
    "raised" to palette.raised.rgbHex(),
    "accent" to palette.accent.rgbHex(),
    "text" to palette.text.rgbHex(),
    "muted" to palette.muted.rgbHex(),
).joinToString(",") { (key, value) -> "slothstream_osd-$key=$value" }
