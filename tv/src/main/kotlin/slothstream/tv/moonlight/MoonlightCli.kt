package slothstream.tv.moonlight

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.Image
import java.io.File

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

    /** The apps [host] offers, hidden ones left out; null when the PC cannot be reached. */
    suspend fun apps(host: String): List<GameApp>? = runInterruptible(ioDispatcher) {
        val process = ProcessBuilder(
            "flatpak",
            "run",
            "com.moonlight_stream.Moonlight",
            "list",
            host,
            "--csv",
        ).redirectError(ProcessBuilder.Redirect.DISCARD).start()
        val output = process.inputStream.bufferedReader().readText()
        if (process.waitFor() != 0) return@runInterruptible null
        parseApps(
            host = host,
            csv = output,
        )
    }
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
