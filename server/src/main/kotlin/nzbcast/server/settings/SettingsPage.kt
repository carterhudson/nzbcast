package nzbcast.server.settings

import io.ktor.client.HttpClient
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.ktor.ext.inject
import nzbcast.server.sources.IndexerStatus
import nzbcast.server.sources.NewznabClient
import nzbcast.server.isSameOrigin
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receiveParameters
import io.ktor.server.response.respond
import io.ktor.server.html.respondHtml
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import nzbcast.server.Settings
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import kotlin.io.path.exists
import kotlin.io.path.readLines
import kotlin.io.path.writeText
import kotlin.system.exitProcess
import kotlin.time.Duration.Companion.seconds
import kotlinx.html.FlowContent
import kotlinx.html.FormMethod
import kotlinx.html.HTML
import kotlinx.html.a
import kotlinx.html.body
import kotlinx.html.div
import kotlinx.html.footer
import kotlinx.html.form
import kotlinx.html.h1
import kotlinx.html.h2
import kotlinx.html.head
import kotlinx.html.header
import kotlinx.html.id
import kotlinx.html.label
import kotlinx.html.lang
import kotlinx.html.meta
import kotlinx.html.option
import kotlinx.html.p
import kotlinx.html.passwordInput
import kotlinx.html.section
import kotlinx.html.select
import kotlinx.html.span
import kotlinx.html.style
import kotlinx.html.submitInput
import kotlinx.html.textInput
import kotlinx.html.title
import kotlinx.html.unsafe

/**
 * A form on the LAN for the server's keys and addresses, reached from the TV's Settings screen. Saving rewrites
 * server.env and exits; systemd (Restart=always) starts the server again with the new values.
 */
fun Route.settingsRoutes(settings: Settings) {
    // Resolved on first request, so the server starts (and /health answers) before it is configured.
    val http by inject<HttpClient>()

    get("/settings") {
        val values = readEnvironment(settings.environmentFile)
        val status = indexerStatus(
            http = http,
            values = values,
        )
        call.respondHtml {
            settingsPage(
                values = values,
                saved = false,
                indexerStatus = status,
            )
        }
    }
    post("/settings") {
        if (!call.isSameOrigin()) return@post call.respond(HttpStatusCode.Forbidden, "Cross-site request refused")
        val form = call.receiveParameters()
        val values = readEnvironment(settings.environmentFile).toMutableMap()
        // The same sections the form was drawn from, so the empty block account it offered is read too.
        for (field in sections(values).flatMap { it.fields }) {
            val value = form[field.name]?.trim()?.filterNot { it == '\n' || it == '\r' } ?: continue
            // A blank secret means "keep"; a blank plain value clears it.
            if (field.secret && value.isEmpty()) continue
            values[field.name] = value
        }
        writeEnvironment(
            file = settings.environmentFile,
            values = values,
        )
        call.respondHtml {
            settingsPage(
                values = values,
                saved = true,
                indexerStatus = null,
            )
        }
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
    } + values.filterKeys { it !in written }.map { [name, value] -> "$name=$value" }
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

private fun HTML.settingsPage(
    values: Map<String, String>,
    saved: Boolean,
    indexerStatus: IndexerStatus?,
) {
    lang = "en"
    head {
        meta(charset = "utf-8")
        meta(
            name = "viewport",
            content = "width=device-width, initial-scale=1",
        )
        title("NzbCast settings")
        style { unsafe { raw(SETTINGS_STYLE) } }
    }
    body {
        header {
            h1 { +"NzbCast settings" }
            p("muted") {
                +"Saving restarts the server; the TV reconnects by itself. To search the TV from a phone, by typing "
                +"or by voice, open "
                a(href = "/remote") { +"the remote" }
                +" on the phone and bookmark it."
            }
        }
        if (saved) p("saved") { +"Saved. The server is restarting and will be back in a few seconds." }
        form(method = FormMethod.post) {
            div("sections") {
                for (section in sections(values)) {
                    section {
                        h2 { +section.title }
                        p("muted") { +section.description }
                        div("fields") {
                            for (field in section.fields) {
                                field(
                                    field = field,
                                    value = values[field.name].orEmpty(),
                                )
                                // The indexer check sits under its key, the last of its fields.
                                if (field.name == "NEWZNAB_API_KEY") indexerStatus?.let { indexerStatus(it) }
                            }
                        }
                    }
                }
            }
            footer { submitInput { value = "Save and restart" } }
        }
    }
}

private fun FlowContent.field(
    field: Field,
    value: String,
) {
    label("span${field.columns}") {
        htmlFor = field.name
        span("label") { +field.label }
        when {
            field.secret -> passwordInput(name = field.name) {
                id = field.name
                attributes["autocomplete"] = "off"
                placeholder = if (value.isEmpty()) "Not set" else "Set; leave blank to keep"
            }
            field.choices.isNotEmpty() -> select {
                id = field.name
                name = field.name
                for ([choice, choiceLabel] in field.choices) {
                    option {
                        this.value = choice
                        selected = choice == value
                        +choiceLabel
                    }
                }
            }
            else -> textInput(name = field.name) {
                id = field.name
                this.value = value
                field.placeholder?.let { placeholder = it }
            }
        }
        field.hint?.let { span("hint") { +it } }
    }
}

private fun FlowContent.indexerStatus(status: IndexerStatus) {
    when (status) {
        is IndexerStatus.Working -> p("status working") { +"Connected to ${status.name}; the key works." }
        is IndexerStatus.Failed -> p("status failed") { +"Indexer check failed: ${status.reason}" }
    }
}

/** The TV's Canopy palette, so the form looks like the app that links to it. */
private val SETTINGS_STYLE = """
    :root { --ground: #1f2e25; --raised: #2b3b31; --field: #18241d; --line: #3d5044; --accent: #e0b45e;
            --text: #f2ebdd; --muted: #a9b5a0; }
    * { box-sizing: border-box; }
    body { margin: 0; font: 16px/1.45 system-ui, sans-serif; background: var(--ground); color: var(--text); }
    header, .saved, form { max-width: 68rem; margin: 0 auto; padding: 0 1.25rem; }
    header { padding-top: 2.5rem; padding-bottom: 1.5rem; }
    h1 { margin: 0 0 .5rem; font-size: 2rem; letter-spacing: -.01em; }
    h2 { margin: 0; font-size: 1.15rem; }
    a { color: var(--accent); }
    .muted { margin: .25rem 0 0; color: var(--muted); }
    .saved { margin-bottom: 1.25rem; padding: .8rem 1rem; border-radius: 10px; background: var(--accent);
             color: var(--ground); font-weight: 600; }
    .sections { display: grid; gap: 1.25rem; padding-bottom: 6rem; }
    @media (min-width: 60rem) { .sections { grid-template-columns: 1fr 1fr; align-items: start; } }
    section { padding: 1.25rem 1.4rem 1.4rem; border-radius: 14px; background: var(--raised); }
    .fields { display: grid; grid-template-columns: repeat(6, 1fr); gap: 1rem .9rem; margin-top: 1.1rem; }
    label { grid-column: span 6; display: flex; flex-direction: column; gap: .3rem; min-width: 0; }
    @media (min-width: 30rem) {
      .span2 { grid-column: span 2; } .span3 { grid-column: span 3; } .span4 { grid-column: span 4; }
    }
    .label { font-size: .875rem; font-weight: 600; }
    input, select { width: 100%; padding: .6rem .7rem; font: inherit; color: inherit; background: var(--field);
                    border: 1px solid var(--line); border-radius: 8px; }
    input::placeholder { color: #6f7d6c; }
    input:focus, select:focus { outline: 2px solid var(--accent); outline-offset: 1px; border-color: transparent; }
    .hint { color: var(--muted); font-size: .8rem; }
    .status { grid-column: span 6; margin: 0; font-size: .875rem; }
    .working { color: #b9e4a8; }
    .failed { color: #ffb4ab; }
    footer { position: sticky; bottom: 0; margin: 0 -1.25rem; padding: 1rem 1.25rem;
             background: linear-gradient(transparent, var(--ground) 40%); text-align: right; }
    input[type=submit] { width: auto; padding: .7rem 1.6rem; font: inherit; font-weight: 600; color: var(--ground);
                         background: var(--accent); border: 0; border-radius: 999px; cursor: pointer; }
    input[type=submit]:focus-visible { outline: 2px solid var(--text); outline-offset: 2px; }
""".trimIndent()
