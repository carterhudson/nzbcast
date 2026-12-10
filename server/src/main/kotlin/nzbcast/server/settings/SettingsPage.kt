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
import kotlinx.html.TEMPLATE
import kotlinx.html.attributesMapOf
import kotlinx.html.visit
import kotlinx.html.ol
import kotlinx.html.OL
import nzbcast.server.blockNumbers
import kotlinx.html.script
import kotlinx.html.li
import kotlinx.html.hiddenInput
import kotlinx.html.button
import kotlinx.html.ButtonType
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
        for (field in FIELDS) {
            val value = form[field.name]?.clean() ?: continue
            // A blank secret means "keep"; a blank plain value clears it.
            if (field.secret && value.isEmpty()) continue
            values[field.name] = value
        }
        for (name in form.names()) {
            val match = BLOCK_FIELD.matchEntire(name) ?: continue
            val value = form[name]?.clean() ?: continue
            // The page never holds a saved account's password, so a blank one keeps it.
            if (match.groupValues[2] == "PASS" && value.isEmpty()) continue
            values[name] = value
        }
        // A removed account comes back with a blank host: forget everything it had.
        val removed = values.keys.filterTo(mutableSetOf()) { name ->
            val number = BLOCK_FIELD.matchEntire(name)?.groupValues?.get(1) ?: return@filterTo false
            values["USENET_BLOCK_${number}_HOST"].isNullOrBlank()
        }
        values -= removed
        writeEnvironment(
            file = settings.environmentFile,
            values = values,
            removed = removed,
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

/** Keeps lines this form does not manage, in place, drops the [removed] names, and replaces or appends the rest. */
internal fun writeEnvironment(
    file: Path,
    values: Map<String, String>,
    removed: Set<String> = emptySet(),
) {
    val existing = (if (file.exists()) file.readLines() else emptyList())
        .filterNot { line -> '=' in line && line.substringBefore('=').trim() in removed }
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
                for (section in SECTIONS) {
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
                    if (section.title == "Usenet provider") blockAccounts(values)
                }
            }
            footer { submitInput { value = "Save and restart" } }
        }
    }
}

/** The block accounts as a list, with a row of fields and Add below it. */
private fun FlowContent.blockAccounts(values: Map<String, String>) {
    val numbers = blockNumbers(values)
    section {
        h2 { +"Block accounts" }
        p("muted") {
            +"Optional. Asked in order for articles the provider has lost. Pick ones on other backbones, or one "
            +"provider's servers in other regions, where other takedown laws apply. Servers on one plan share its "
            +"connection limit."
        }
        ol("blocks") {
            id = "blocks"
            attributes["data-next"] = "${(numbers.maxOrNull() ?: 0) + 1}"
            for (number in numbers) {
                blockRow(number) { part -> values["USENET_BLOCK_${number}_$part"].orEmpty() }
            }
        }
        // The row Add copies, filled in by the script.
        // kotlinx.html offers template only inside phrasing content, though HTML allows it here.
        TEMPLATE(
            initialAttributes = attributesMapOf("id", "block-row"),
            consumer = consumer,
        ).visit { ol { blockRow(number = null) { "" } } }
        p("muted") {
            id = "blocks-empty"
            if (numbers.isNotEmpty()) attributes["hidden"] = ""
            +"No block accounts yet."
        }
        div("fields") {
            for (field in NEW_BLOCK_FIELDS) {
                field(
                    field = field,
                    value = "",
                )
            }
            button(classes = "add", type = ButtonType.button) {
                id = "block-add"
                +"Add"
            }
        }
        p("hint") { +"Added and removed accounts take effect when you save." }
        script { unsafe { raw(BLOCKS_SCRIPT) } }
    }
}

/**
 * One block account: its host over tags for port, user and connections, with the defaults a blank port or count
 * means. Hidden inputs carry it to the save; a row with no [number] is the script's copy, which names them itself.
 */
private fun OL.blockRow(
    number: Int?,
    value: (part: String) -> String,
) {
    li {
        for (part in listOf("HOST", "PORT", "USER", "PASS", "CONNECTIONS")) {
            hiddenInput {
                attributes["data-part"] = part
                number?.let { name = "USENET_BLOCK_${it}_$part" }
                // The password stays on the server; a blank one keeps it.
                if (part != "PASS") this.value = value(part)
            }
        }
        div("account") {
            span("host") { +value("HOST") }
            div("tags") {
                span("tag port") { +"Port ${value("PORT").ifBlank { "563" }}" }
                span("tag user") {
                    if (value("USER").isBlank()) attributes["hidden"] = ""
                    +value("USER")
                }
                span("tag connections") { +"${value("CONNECTIONS").ifBlank { "10" }} connections" }
            }
        }
        button(classes = "remove", type = ButtonType.button) {
            attributes["data-remove"] = ""
            +"Remove"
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
    header, .saved, form { max-width: 40rem; margin: 0 auto; padding: 0 1.25rem; }
    header { padding-top: 2.5rem; padding-bottom: 1.5rem; }
    h1 { margin: 0 0 .5rem; font-size: 2rem; letter-spacing: -.01em; }
    h2 { margin: 0; font-size: 1.15rem; }
    a { color: var(--accent); }
    .muted { margin: .25rem 0 0; color: var(--muted); }
    .saved { margin-bottom: 1.25rem; padding: .8rem 1rem; border-radius: 10px; background: var(--accent);
             color: var(--ground); font-weight: 600; }
    .sections { display: grid; gap: 1.25rem; padding-bottom: 6rem; }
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
    .blocks { list-style: none; margin: 1rem 0 0; padding: 0; display: grid; gap: .5rem; }
    .blocks { counter-reset: block; }
    .blocks li { counter-increment: block; display: flex; align-items: center; gap: .9rem;
                 padding: .75rem .75rem .75rem .9rem; border: 1px solid var(--line); border-radius: 12px;
                 background: var(--field); }
    /* The order accounts are asked in; a removed row stops counting. */
    .blocks li::before { content: counter(block); flex: none; display: grid; place-items: center; width: 1.8rem;
                         height: 1.8rem; border-radius: 50%; background: var(--raised); color: var(--accent);
                         font-size: .85rem; font-weight: 700; }
    .blocks li[hidden], .tag[hidden] { display: none; }
    .account { flex: 1; min-width: 0; display: grid; gap: .4rem; }
    .host { font-weight: 600; overflow-wrap: anywhere; }
    .tags { display: flex; flex-wrap: wrap; gap: .35rem; }
    .tag { padding: .1rem .6rem; border-radius: 999px; background: var(--raised); color: var(--muted);
           font-size: .8rem; }
    #blocks-empty { margin-top: 1rem; }
    button { font: inherit; font-weight: 600; border-radius: 999px; cursor: pointer; }
    .remove { padding: .35rem .9rem; color: var(--muted); background: transparent; border: 1px solid var(--line); }
    .add { grid-column: span 4; justify-self: end; align-self: start; margin-top: 1.55rem; padding: .55rem 1.4rem;
           color: var(--accent); background: transparent; border: 1px solid var(--accent); }
    button:focus-visible { outline: 2px solid var(--accent); outline-offset: 2px; }
    footer { position: sticky; bottom: 0; margin: 0 -1.25rem; padding: 1rem 1.25rem;
             background: linear-gradient(transparent, var(--ground) 40%); text-align: right; }
    input[type=submit] { width: auto; padding: .7rem 1.6rem; font: inherit; font-weight: 600; color: var(--ground);
                         background: var(--accent); border: 0; border-radius: 999px; cursor: pointer; }
    input[type=submit]:focus-visible { outline: 2px solid var(--text); outline-offset: 2px; }
""".trimIndent()

private val BLOCK_FIELD = Regex("USENET_BLOCK_(\\d+)_(HOST|PORT|USER|PASS|CONNECTIONS)")

/** A form value on one line. */
private fun String.clean(): String = trim().filterNot { it == '\n' || it == '\r' }

/** Add puts the fields' account in the list as hidden inputs; Remove blanks a row's host, which the save drops. */
private val BLOCKS_SCRIPT = """
    (function () {
      var list = document.getElementById('blocks');
      var empty = document.getElementById('blocks-empty');
      var next = Number(list.dataset.next);
      var parts = ['HOST', 'PORT', 'USER', 'PASS', 'CONNECTIONS'];
      var input = function (part) { return document.getElementById('NEW_BLOCK_' + part); };
      var refresh = function () { empty.hidden = list.querySelector('li:not([hidden])') !== null; };
      var add = function () {
        var value = function (part) { return input(part).value.trim(); };
        if (!value('HOST')) { input('HOST').focus(); return; }
        var number = next++;
        var row = document.getElementById('block-row').content.querySelector('li').cloneNode(true);
        row.querySelectorAll('[data-part]').forEach(function (hidden) {
          hidden.name = 'USENET_BLOCK_' + number + '_' + hidden.dataset.part;
          hidden.value = value(hidden.dataset.part);
        });
        row.querySelector('.host').textContent = value('HOST');
        row.querySelector('.port').textContent = 'Port ' + (value('PORT') || '563');
        row.querySelector('.user').textContent = value('USER');
        row.querySelector('.user').hidden = !value('USER');
        row.querySelector('.connections').textContent = (value('CONNECTIONS') || '10') + ' connections';
        list.append(row);
        parts.forEach(function (part) { input(part).value = ''; });
        refresh();
      };
      document.getElementById('block-add').addEventListener('click', add);
      // Enter in the Add fields adds the account instead of saving the whole form.
      parts.forEach(function (part) {
        input(part).addEventListener('keydown', function (event) {
          if (event.key === 'Enter') { event.preventDefault(); add(); }
        });
      });
      list.addEventListener('click', function (event) {
        var button = event.target.closest('[data-remove]');
        if (!button) return;
        var row = button.closest('li');
        row.querySelector('[data-part=HOST]').value = '';
        row.hidden = true;
        refresh();
      });
    })();
""".trimIndent()
