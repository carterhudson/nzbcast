package slothstream.server.settings

import io.ktor.client.HttpClient
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.ktor.ext.inject
import slothstream.server.sources.IndexerStatus
import slothstream.server.sources.NewznabClient
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receiveParameters
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import slothstream.server.Settings
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import kotlin.io.path.exists
import kotlin.io.path.readLines
import kotlin.io.path.writeText
import kotlin.system.exitProcess
import kotlin.time.Duration.Companion.seconds

/**
 * A form on the LAN for the server's keys and addresses, reached from the TV's Settings screen. Saving rewrites
 * server.env and exits; systemd (Restart=always) starts the server again with the new values.
 */
fun Route.settingsRoutes(settings: Settings) {
    // Resolved on first request, so the server starts (and /health answers) before it is configured.
    val http by inject<HttpClient>()

    get("/settings") {
        val values = readEnvironment(settings.environmentFile)
        call.respondText(
            text = page(
                values = values,
                saved = false,
                indexerStatus = indexerStatus(
                    http = http,
                    values = values,
                ),
            ),
            contentType = ContentType.Text.Html,
        )
    }
    post("/settings") {
        // A page on another site could post this form from a browser on the LAN; only accept our own.
        val origin = call.request.headers[HttpHeaders.Origin]
        val host = call.request.headers[HttpHeaders.Host]
        if (origin != null && origin.substringAfter("://") != host) {
            return@post call.respond(HttpStatusCode.Forbidden, "Cross-site request refused")
        }
        val form = call.receiveParameters()
        val values = readEnvironment(settings.environmentFile).toMutableMap()
        for (field in FIELDS) {
            val value = form[field.name]?.trim()?.filterNot { it == '\n' || it == '\r' } ?: continue
            // A blank secret means "keep"; a blank plain value clears it.
            if (field.secret && value.isEmpty()) continue
            values[field.name] = value
        }
        writeEnvironment(
            file = settings.environmentFile,
            values = values,
        )
        call.respondText(
            text = page(
                values = values,
                saved = true,
                indexerStatus = null,
            ),
            contentType = ContentType.Text.Html,
        )
        CoroutineScope(Dispatchers.Default).launch {
            delay(1.seconds) // let the response leave first
            exitProcess(0)
        }
    }
}

internal fun readEnvironment(file: Path): Map<String, String> = if (!file.exists()) {
    emptyMap()
} else {
    file.readLines()
        .filter { '=' in it && !it.trimStart().startsWith("#") }
        .associate { it.substringBefore('=').trim() to it.substringAfter('=') }
}

/** Keeps lines this form does not manage, in place, and replaces or appends the rest. */
internal fun writeEnvironment(
    file: Path,
    values: Map<String, String>,
) {
    val existing = if (file.exists()) file.readLines() else emptyList()
    val written = mutableSetOf<String>()
    val lines = existing.map { line ->
        val name = line.substringBefore('=').trim()
        if ('=' in line && name in values) {
            written += name
            "$name=${values.getValue(name)}"
        } else {
            line
        }
    } + values.filterKeys { it !in written }.map { (name, value) -> "$name=$value" }
    if (!file.exists()) {
        Files.createDirectories(file.parent)
        Files.createFile(file, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))
    }
    file.writeText(lines.joinToString(separator = "\n", postfix = "\n"))
}

/** The saved indexer's status; null until both its URL and key are set. */
private suspend fun indexerStatus(
    http: HttpClient,
    values: Map<String, String>,
): IndexerStatus? {
    val url = values["NEWZNAB_URL"]?.takeIf { it.isNotBlank() } ?: return null
    val apiKey = values["NEWZNAB_API_KEY"]?.takeIf { it.isNotBlank() } ?: return null

    return withTimeoutOrNull(INDEXER_CHECK_TIMEOUT) {
        NewznabClient(
            http = http,
            baseUrl = url,
            apiKey = apiKey,
        ).status()
    } ?: IndexerStatus.Failed("No answer in ${INDEXER_CHECK_TIMEOUT.inWholeSeconds} seconds")
}

private val INDEXER_CHECK_TIMEOUT = 10.seconds

private fun page(
    values: Map<String, String>,
    saved: Boolean,
    indexerStatus: IndexerStatus?,
): String = buildString {
    append(
        """
        <!DOCTYPE html>
        <html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
        <title>SlothStream settings</title>
        <style>
          body { font: 16px system-ui, sans-serif; max-width: 34rem; margin: 2rem auto; padding: 0 1rem;
                 background: #141218; color: #e6e1e5; }
          label { display: block; margin-top: 1rem; }
          input, select { width: 100%; box-sizing: border-box; padding: .5rem; margin-top: .25rem; font: inherit;
                  background: #211f26; color: inherit; border: 1px solid #49454f; border-radius: 6px; }
          button { margin-top: 1.5rem; padding: .6rem 1.4rem; font: inherit; border-radius: 6px; }
          .note { color: #a8a4ad; }
          .hint { display: block; margin-top: .25rem; color: #a8a4ad; font-size: .875rem; }
          .status { margin: .5rem 0 0; font-size: .875rem; }
          .working { color: #c8f7c5; }
          .failed { color: #ffb4ab; }
          .saved { padding: .8rem 1rem; border-radius: 6px; background: #1e4620; color: #c8f7c5; font-weight: 600; }
        </style></head><body>
        <h1>SlothStream settings</h1>
        """.trimIndent(),
    )
    if (saved) append("""<p class="saved">Saved. The server is restarting and will be back in a few seconds.</p>""")
    append("""<form method="post">""")
    for (field in FIELDS) {
        val value = values[field.name].orEmpty()
        append("""<label for="${field.name}">${field.label}""")
        if (field.secret) {
            val placeholder = if (value.isEmpty()) "Not set" else "Set; leave blank to keep"
            append(
                """<input id="${field.name}" name="${field.name}" type="password" autocomplete="off" """ +
                    """placeholder="$placeholder">""",
            )
        } else if (field.choices.isNotEmpty()) {
            append("""<select id="${field.name}" name="${field.name}">""")
            for ((choice, choiceLabel) in field.choices) {
                val selected = if (choice == value) " selected" else ""
                append("""<option value="$choice"$selected>$choiceLabel</option>""")
            }
            append("</select>")
        } else {
            append("""<input id="${field.name}" name="${field.name}" value="${value.escapeHtml()}">""")
        }
        field.hint?.let { append("""<span class="hint">${it.escapeHtml()}</span>""") }
        append("</label>")
        // The indexer check sits under its key, the last of its fields.
        if (field.name == "NEWZNAB_API_KEY") indexerStatus?.let { append(it.html()) }
    }
    append("""<button type="submit">Save and restart</button></form></body></html>""")
}

private fun String.escapeHtml() =
    replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

private fun IndexerStatus.html(): String = when (this) {
    is IndexerStatus.Working -> """<p class="status working">Connected to ${name.escapeHtml()}; the key works.</p>"""
    is IndexerStatus.Failed -> """<p class="status failed">Indexer check failed: ${reason.escapeHtml()}</p>"""
}
