package nzbcast.web

import kotlinx.browser.window
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import nzbcast.tv.input.ButtonEvent
import nzbcast.tv.input.PadButton
import org.w3c.dom.events.Event
import org.w3c.dom.events.KeyboardEvent

/** The keys that stand in for pad buttons, as on the TV. The app has no text fields, so no key is needed for typing. */
private val KEY_BUTTONS = mapOf(
    "ArrowUp" to PadButton.UP,
    "ArrowDown" to PadButton.DOWN,
    "ArrowLeft" to PadButton.LEFT,
    "ArrowRight" to PadButton.RIGHT,
    "Enter" to PadButton.CONFIRM,
    " " to PadButton.CONFIRM, // held: CONFIRM_HELD, like Cross
    "Escape" to PadButton.BACK,
    // Held Triangle in one press: removes from Continue watching on Home, deletes a letter in Search.
    "Delete" to PadButton.NORTH_HELD,
    "Backspace" to PadButton.NORTH_HELD,
    // Square on a pad: the releases of the focused episode or movie.
    "s" to PadButton.WEST,
    "S" to PadButton.WEST,
)

/**
 * The keyboard as button events, so it moves, selects and goes back as the pad does. The keys are taken before Compose
 * sees them, so Enter selects whatever has focus on the page, and the browser's own key repeat is dropped:
 * withGestures repeats held directions itself.
 */
fun keyboardButtonEvents(): Flow<ButtonEvent> = callbackFlow {
    val down = mutableSetOf<String>()
    val listener: (Event) -> Unit = listener@{ event ->
        // pressEnter's own synthetic Enter must reach Compose, not come back here as another select.
        if (!event.isTrusted) return@listener
        val key = event.unsafeCast<KeyboardEvent>().key
        val button = KEY_BUTTONS[key] ?: return@listener
        event.preventDefault()
        event.stopPropagation()
        when (event.type) {
            "keydown" -> if (down.add(key)) trySend(ButtonEvent.Down(button))
            "keyup" -> if (down.remove(key)) trySend(ButtonEvent.Up)
        }
    }
    window.addEventListener("keydown", listener, true)
    window.addEventListener("keyup", listener, true)
    awaitClose {
        window.removeEventListener("keydown", listener, true)
        window.removeEventListener("keyup", listener, true)
    }
}
