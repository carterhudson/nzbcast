package nzbcast.tv.moonlight

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.Image
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Asks Moonlight's command line which PC it is paired with and what that PC offers. */
class MoonlightCli(
    private val settings: MoonlightSettings = MoonlightSettings(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** The paired PC's name; null until Moonlight has paired with one. */
    fun host(): String? = settings.hostName()

    /** The box art Moonlight cached at [path]; null when the file is missing or unreadable. */
    suspend fun boxArt(path: String): ImageBitmap? = runInterruptible(ioDispatcher) {
        runCatching { Image.makeFromEncoded(File(path).readBytes()).toComposeImageBitmap() }.getOrNull()
    }

    /** The apps [host] offers, hidden ones left out; null when the PC cannot be reached or Moonlight hangs. */
    suspend fun apps(host: String): List<GameApp>? = runInterruptible(ioDispatcher) {
        val output = runWithTimeout(
            command = listOf("flatpak", "run", "com.moonlight_stream.Moonlight", "list", host, "--csv"),
            timeout = LIST_TIMEOUT,
        ) ?: return@runInterruptible null
        parseApps(
            host = host,
            csv = output,
        )
    }
}

/** Longer than a reachable PC takes to answer. `moonlight list` can hang for good, as after the TV wakes. */
private val LIST_TIMEOUT = 15.seconds

/**
 * Runs [command] and returns its output; null when it fails or runs past [timeout]. A command that runs over is
 * killed with all its descendants: `flatpak run` leaves its sandbox and the app running when only it is killed.
 */
internal fun runWithTimeout(
    command: List<String>,
    timeout: Duration,
): String? {
    val process = ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start()
    // ponytail: reads output only after exit, so output past the pipe buffer (64 KiB on Linux) would stall until the
    // timeout; app lists are a few KiB.
    if (!process.waitFor(timeout.inWholeMilliseconds, TimeUnit.MILLISECONDS)) {
        process.descendants().forEach { it.destroyForcibly() }
        process.destroyForcibly()
        return null
    }
    if (process.exitValue() != 0) return null
    return process.inputStream.bufferedReader().readText()
}

private val FIELD = Regex("""\s*(?:"([^"]*)"|([^,]*))\s*(?:,|$)""")

/**
 * Reads `moonlight list --csv`: a header, then `"Name",ID,HDR,Collection,Hidden,Direct launch,"Box art URL"` per app.
 * Null when the header is missing, which is how Moonlight reports a PC it could not reach.
 */
internal fun parseApps(host: String, csv: String): List<GameApp>? {
    val lines = csv.lines().filter { it.isNotBlank() }
    if (lines.firstOrNull()?.startsWith("Name,") != true) return null
    return lines.drop(1).mapNotNull { line ->
        // ponytail: no escaped quotes inside names; Sunshine app names have not needed them yet.
        val fields = FIELD.findAll(line).map { it.groupValues[1].ifEmpty { it.groupValues[2] } }.toList()
        if (fields.size < 7 || fields[4] == "true") return@mapNotNull null
        GameApp(
            host = host,
            id = fields[1].toIntOrNull() ?: return@mapNotNull null,
            name = fields[0],
            // Not URI(): Moonlight leaves the spaces in its cache path unescaped.
            boxArt = fields[6].takeIf { it.startsWith("file://") }?.let { File(it.removePrefix("file://")) },
        )
    }
}
