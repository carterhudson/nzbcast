package nzbcast.server.remote

import kotlinx.html.ButtonType
import kotlinx.html.HTML
import kotlinx.html.InputType
import kotlinx.html.body
import kotlinx.html.button
import kotlinx.html.form
import kotlinx.html.h1
import kotlinx.html.head
import kotlinx.html.id
import kotlinx.html.input
import kotlinx.html.lang
import kotlinx.html.meta
import kotlinx.html.p
import kotlinx.html.script
import kotlinx.html.style
import kotlinx.html.title
import kotlinx.html.unsafe

/**
 * A text box that searches on the TV as you type. The phone keyboard's own mic button dictates into it, so voice
 * search needs nothing on the box. Typing is sent 300 ms after it pauses; Enter sends at once and closes the keyboard.
 */
internal fun HTML.remotePage() {
    lang = "en"
    head {
        meta(charset = "utf-8")
        meta(
            name = "viewport",
            content = "width=device-width, initial-scale=1",
        )
        title("NzbCast remote")
        style { unsafe { raw(REMOTE_STYLE) } }
    }
    body {
        h1 { +"Search on the TV" }
        form {
            id = "form"
            input(type = InputType.search) {
                id = "query"
                autoFocus = true
                autoComplete = "off"
                placeholder = "Title"
                attributes["autocapitalize"] = "off"
                attributes["enterkeyhint"] = "search"
                attributes["aria-label"] = "Title"
            }
            button(type = ButtonType.button) {
                id = "clear"
                +"Clear"
            }
        }
        p { +"Type, or tap the microphone on your keyboard to say a title. Results appear on the TV as you go." }
        script { unsafe { raw(REMOTE_SCRIPT) } }
    }
}

private val REMOTE_STYLE = """
    body { font: 18px system-ui, sans-serif; margin: 0; padding: 1.5rem 1rem; background: #1F2E25; color: #F2EBDD; }
    h1 { font-size: 1.25rem; margin: 0 0 1rem; }
    form { display: flex; gap: .5rem; }
    input { flex: 1; min-width: 0; padding: .8rem 1rem; font: inherit; color: inherit; background: #2B3B31;
            border: 2px solid #2B3B31; border-radius: 10px; }
    input:focus { outline: none; border-color: #E0B45E; }
    button { padding: .8rem 1rem; font: inherit; color: #F2EBDD; background: #2B3B31; border: 0; border-radius: 10px; }
    p { color: #A9B5A0; font-size: .9rem; }
""".trimIndent()

private val REMOTE_SCRIPT = """
    const query = document.getElementById("query");
    let timer;
    const send = () => fetch("/remote/query", {
      method: "POST", headers: { "Content-Type": "text/plain" }, body: query.value,
    });
    query.addEventListener("input", () => { clearTimeout(timer); timer = setTimeout(send, 300); });
    document.getElementById("form").addEventListener("submit", (event) => {
      event.preventDefault(); clearTimeout(timer); send(); query.blur();
    });
    document.getElementById("clear").addEventListener("click", () => { query.value = ""; send(); query.focus(); });
""".trimIndent()
