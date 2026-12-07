package slothstream.tv

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import slothstream.tv.input.GamepadReader
import slothstream.tv.player.MpvRemote
import java.io.IOException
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
        command = listOf("flatpak", "run", "com.moonlight_stream.Moonlight"),
        onStart = { gamepad.paused = true },
        onExit = { gamepad.paused = false },
    )

    /** The app keeps the controller and forwards presses to mpv over IPC (see MpvRemote). */
    suspend fun launchPlayer(
        streamUrl: String,
        title: String,
    ) = launch(
        command = listOf(
            "mpv",
            "--fs",
            "--hwdec=auto",
            "--audio-channels=auto", // pass surround through when the sink has it
            "--input-ipc-server=${player.socketPath}",
            "--force-media-title=$title",
            streamUrl,
        ),
        onStart = { player.active = true },
        onExit = { player.active = false },
    )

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
