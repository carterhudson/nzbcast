package nzbcast.tv.moonlight

import java.io.File

private const val GENERAL = "[General]"
private const val HOSTS = "[hosts]"

/**
 * Reads and writes the stream quality in Moonlight's settings file (Qt's ini format, keys under [General]). Only
 * while Moonlight is closed: it rewrites the file from memory as it exits.
 */
class MoonlightSettings(
    /** Moonlight's settings file, which also holds its pairing (see [PairedHost]). */
    val file: File = File(
        System.getProperty("user.home"),
        ".var/app/com.moonlight_stream.Moonlight/config/Moonlight Game Streaming Project/Moonlight.conf",
    ),
) {
    /** The saved quality; null until one has been written (Moonlight then uses its own defaults). */
    fun read(): StreamQuality? {
        val values = general()
        return StreamQuality(
            width = values["width"]?.toIntOrNull() ?: return null,
            height = values["height"]?.toIntOrNull() ?: return null,
            fps = values["fps"]?.toIntOrNull() ?: return null,
            bitrateKbps = values["bitrate"]?.toIntOrNull() ?: return null,
        )
    }

    fun write(quality: StreamQuality) {
        val updates = mapOf(
            "width" to quality.width,
            "height" to quality.height,
            "fps" to quality.fps,
            "bitrate" to quality.bitrateKbps,
            // Otherwise Moonlight recomputes the bitrate from the resolution when its settings page opens.
            "autoadjustbitrate" to false,
        ).mapValues { it.value.toString() }
        val lines = if (file.exists()) file.readLines().toMutableList() else mutableListOf()
        var start = lines.indexOf(GENERAL)
        if (start < 0) {
            lines.add(0, GENERAL)
            start = 0
        }
        val end = (start + 1 until lines.size).firstOrNull { lines[it].startsWith("[") } ?: lines.size
        val section = lines.subList(start + 1, end)
        section.removeAll { line -> updates.keys.any { line.startsWith("$it=") } }
        section.addAll(updates.map { (key, value) -> "$key=$value" })
        file.parentFile.mkdirs()
        file.writeText(lines.joinToString("\n", postfix = "\n"))
    }

    /** The first paired PC's name, from `1\hostname=` under [hosts]; null before any pairing. */
    fun hostName(): String? = section(HOSTS)["1\\hostname"]?.takeIf { it.isNotBlank() }

    private fun general(): Map<String, String> = section(GENERAL)

    private fun section(header: String): Map<String, String> {
        if (!file.exists()) return emptyMap()
        return file.readLines()
            .dropWhile { it != header }
            .drop(1)
            .takeWhile { !it.startsWith("[") }
            .mapNotNull { line -> line.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }
            .toMap()
    }
}
