package slothstream.tv.moonlight

import java.io.File

/**
 * Tunes Moonlight between sessions, as it cannot change quality during one: before a launch it makes sure a quality
 * is set; after, it reads the session's figures from Moonlight's log and sets the next session's quality.
 */
class MoonlightTuner(
    private val settings: MoonlightSettings = MoonlightSettings(),
    val log: File = File(System.getProperty("java.io.tmpdir"), "slothstream-moonlight.log"),
) {
    fun beforeLaunch(screenHeight: Int) {
        if (settings.read() == null) settings.write(startingQuality(screenHeight))
    }

    fun afterSession(screenHeight: Int) {
        val current = settings.read() ?: return
        val stats = log.takeIf { it.exists() }?.readText()?.let(::parseSessionStats) ?: return
        val next = tune(
            current = current,
            stats = stats,
            screenHeight = screenHeight,
        )
        if (next != current) {
            println("Moonlight: $stats; next session $current -> $next")
            settings.write(next)
        }
    }
}
