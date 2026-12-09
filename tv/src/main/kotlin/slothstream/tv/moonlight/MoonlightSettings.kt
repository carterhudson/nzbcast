package slothstream.tv.moonlight

import java.io.File

private const val GENERAL = "[General]"
private const val HOSTS = "[hosts]"
private const val DEFAULT_HTTP_PORT = 47989

/**
 * Reads and writes the stream quality in Moonlight's settings file (Qt's ini format, keys under [General]). Only
 * while Moonlight is closed: it rewrites the file from memory as it exits.
 */
class MoonlightSettings(
    private val file: File = File(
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

    /** Where the paired PC answers Moonlight's HTTPS requests; null before any pairing. */
    fun hostHttpsAddress(): String? {
        val hosts = section(HOSTS)
        val address = hosts["1\\manualaddress"]?.takeIf { it.isNotBlank() }
            ?: hosts["1\\localaddress"]?.takeIf { it.isNotBlank() }
            ?: return null
        // Sunshine serves HTTPS five ports below its HTTP port (47989 -> 47984).
        val httpPort = hosts["1\\localport"]?.toIntOrNull()?.takeIf { it > 0 } ?: DEFAULT_HTTP_PORT
        return "$address:${httpPort - 5}"
    }

    /** The certificate, in PEM, that Moonlight presents to the PC as its paired client. */
    fun clientCertificate(): String? = section(GENERAL)["certificate"]?.qtByteArray()

    /** The private key, in PKCS#8 PEM, that goes with [clientCertificate]. */
    fun clientKey(): String? = section(GENERAL)["key"]?.qtByteArray()

    /** The PC's certificate, in PEM, that Moonlight pinned when it paired. */
    fun hostCertificate(): String? = section(HOSTS)["1\\srvcert"]?.qtByteArray()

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

/** Qt writes a byte array as `@ByteArray(...)`, quoted when it holds spaces, with newlines as `\n`. */
internal fun String.qtByteArray(): String? = removeSurrounding("\"")
    .takeIf { it.startsWith("@ByteArray(") && it.endsWith(")") }
    ?.removeSurrounding(prefix = "@ByteArray(", suffix = ")")
    ?.replace("\\n", "\n")
