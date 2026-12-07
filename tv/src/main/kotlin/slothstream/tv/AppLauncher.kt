package slothstream.tv

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import slothstream.tv.input.GamepadReader
import java.io.IOException

/**
 * Starts full-screen apps on top of the TV app. cage shows the newest window, so the TV app
 * comes back on its own when the launched app exits.
 */
class AppLauncher(
    private val gamepad: GamepadReader,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    suspend fun launchMoonlight() = launch(listOf("flatpak", "run", "com.moonlight_stream.Moonlight"))

    private suspend fun launch(command: List<String>) {
        if (gamepad.paused) return // another app is already in front
        gamepad.paused = true
        try {
            withContext(ioDispatcher) { ProcessBuilder(command).inheritIO().start().waitFor() }
        } catch (exception: IOException) {
            System.err.println("Could not start ${command.first()}: ${exception.message}")
        } finally {
            gamepad.paused = false
        }
    }
}
