package nzbcast.tv.input

import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.awt.KeyEventDispatcher
import java.awt.KeyboardFocusManager
import java.awt.event.KeyEvent

/** The keyboard keys that stand in for pad buttons. Enter is left to Compose, which already clicks with it. */
private val KEY_BUTTONS = mapOf(
    KeyEvent.VK_UP to PadButton.UP,
    KeyEvent.VK_DOWN to PadButton.DOWN,
    KeyEvent.VK_LEFT to PadButton.LEFT,
    KeyEvent.VK_RIGHT to PadButton.RIGHT,
    KeyEvent.VK_SPACE to PadButton.CONFIRM, // held: CONFIRM_HELD, like Cross
    KeyEvent.VK_ESCAPE to PadButton.BACK,
    // Held Triangle in one press: removes from Continue watching on Home, deletes a letter on Search.
    KeyEvent.VK_DELETE to PadButton.NORTH_HELD,
    KeyEvent.VK_BACK_SPACE to PadButton.NORTH_HELD,
)

/**
 * The keyboard as button events, so it navigates, selects and holds exactly as the pad does. The keys are taken before
 * Compose sees them, and the OS's own key repeat is dropped: withGestures repeats held directions itself.
 */
internal fun keyboardButtonEvents(): Flow<ButtonEvent> = callbackFlow {
    val down = mutableSetOf<Int>()
    val dispatcher = KeyEventDispatcher { event ->
        val button = KEY_BUTTONS[event.keyCode] ?: return@KeyEventDispatcher false

        when (event.id) {
            KeyEvent.KEY_PRESSED -> if (down.add(event.keyCode)) trySend(ButtonEvent.Down(button))
            KeyEvent.KEY_RELEASED -> if (down.remove(event.keyCode)) trySend(ButtonEvent.Up)
        }
        true
    }

    val focusManager = KeyboardFocusManager.getCurrentKeyboardFocusManager()
    focusManager.addKeyEventDispatcher(dispatcher)
    awaitClose { focusManager.removeKeyEventDispatcher(dispatcher) }
}
