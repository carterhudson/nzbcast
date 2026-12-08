package slothstream.tv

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
 * Starts full-screen apps on top of the TV app. cage shows the newest window, so the TV app
 * comes back on its own when the launched app exits.
 */
class AppLauncher(
    private val gamepad: GamepadReader,
    private val player: MpvRemote,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val running = AtomicBoolean(false)

    /** Moonlight reads the controller itself, so the app stops reading it until Moonlight exits. */
    suspend fun launchMoonlight() = launch(
        command = listOf(
            "flatpak",
            "run",
            // Moonlight's menus are sized for a monitor; on a 4K TV they are unreadable without scaling.
            "--env=QT_SCALE_FACTOR=${moonlightScale()}",
            "com.moonlight_stream.Moonlight",
        ),
        onStart = { gamepad.paused = true },
        onExit = { gamepad.paused = false },
    )

    /**
     * Plays [streamUrl] from [start] and returns where playback stopped, or null if mpv never reported a
     * position. Each position polled along the way goes to [onProgress], so a crash or power cut loses only seconds.
     * The app keeps the controller and forwards presses to mpv over IPC (see MpvRemote).
     */
    suspend fun launchPlayer(
        streamUrl: String,
        title: String,
        start: StartPosition,
        anime: Boolean,
        languageCodes: List<String>,
        savedTracks: TrackChoice?,
        onProgress: (PlaybackPosition) -> Unit,
        onTracks: (TrackChoice) -> Unit,
    ): PlaybackPosition? = coroutineScope {
        var lastPosition: PlaybackPosition? = null
        var lastTracks: TrackChoice? = null
        val poller = launch {
            while (true) {
                delay(5.seconds)
                player.position()?.let { position ->
                    lastPosition = position
                    onProgress(position)
                }
                player.tracks()?.let { lastTracks = it }
            }
        }
        launch(
            command = listOf(
                "mpv",
                "--fs",
                "--audio-channels=auto", // pass surround through when the sink has it
                "--input-ipc-server=${player.socketPath}",
                "--force-media-title=$title",
                "--start=${start.mpvArgument()}",
                *languageArguments(
                    anime = anime,
                    language = languageCodes.joinToString(","),
                    saved = savedTracks,
                ).toTypedArray(),
                streamUrl,
            ),
            onStart = { player.active = true },
            onExit = { player.active = false },
        )
        poller.cancel()
        lastTracks?.let(onTracks)
        lastPosition
    }

    private suspend fun launch(
        command: List<String>,
        onStart: () -> Unit,
        onExit: () -> Unit,
    ) {
        if (!running.compareAndSet(false, true)) return // another app is already in front
        onStart()
        try {
            withContext(ioDispatcher) { ProcessBuilder(command).inheritIO().start().waitFor() }
        } catch (exception: IOException) {
            System.err.println("Could not start ${command.first()}: ${exception.message}")
        } finally {
            onExit()
            running.set(false)
        }
    }
}

/** Scales Moonlight's menus to look as they would on a 1080p screen. */
private fun moonlightScale(): Double = (Toolkit.getDefaultToolkit().screenSize.width / 1920.0).coerceAtLeast(1.0)
