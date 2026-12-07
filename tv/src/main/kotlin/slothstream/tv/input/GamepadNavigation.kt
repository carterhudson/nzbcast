package slothstream.tv.input

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import java.awt.KeyboardFocusManager
import java.awt.event.KeyEvent

/** Drives Compose focus from the gamepad: D-pad moves focus, Cross clicks the focused item. */
@Composable
fun GamepadNavigation(
    reader: GamepadReader,
    onBack: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val currentOnBack by rememberUpdatedState(onBack)
    LaunchedEffect(reader) {
        reader.presses().collect { button ->
            when (button) {
                PadButton.UP -> focusManager.moveFocus(FocusDirection.Up)
                PadButton.DOWN -> focusManager.moveFocus(FocusDirection.Down)
                PadButton.LEFT -> focusManager.moveFocus(FocusDirection.Left)
                PadButton.RIGHT -> focusManager.moveFocus(FocusDirection.Right)
                PadButton.CONFIRM -> pressEnter()
                PadButton.BACK -> currentOnBack()
            }
        }
    }
}

/** Compose clickables treat Enter on the focused item as a click, so a synthetic Enter is a select. */
private fun pressEnter() {
    val owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().focusOwner ?: return
    val now = System.currentTimeMillis()
    for (id in listOf(KeyEvent.KEY_PRESSED, KeyEvent.KEY_RELEASED)) {
        owner.dispatchEvent(KeyEvent(owner, id, now, 0, KeyEvent.VK_ENTER, KeyEvent.CHAR_UNDEFINED))
    }
}
