package slothstream.tv.input

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import slothstream.tv.player.MpvRemote
import java.awt.KeyboardFocusManager
import java.awt.event.KeyEvent

/** Drives Compose focus from the gamepad: D-pad moves focus, Cross clicks. While mpv plays, presses go to it. */
@Composable
fun GamepadNavigation(
    reader: GamepadReader,
    player: MpvRemote,
    onBack: () -> Unit,
    /** Triangle, Square and a held Cross go to the screen in front; returns false when it has no use for them. */
    onShortcut: (PadButton) -> Boolean,
) {
    val focusManager = LocalFocusManager.current
    val currentOnBack by rememberUpdatedState(onBack)
    val currentOnShortcut by rememberUpdatedState(onShortcut)
    LaunchedEffect(reader) {
        withContext(Dispatchers.IO) { NavigationSound.warmUp() }
        reader.presses().collect { button ->
            if (player.handle(button)) return@collect
            when (button) {
                PadButton.UP -> moveFocus(focusManager, FocusDirection.Up)
                PadButton.DOWN -> moveFocus(focusManager, FocusDirection.Down)
                PadButton.LEFT -> moveFocus(focusManager, FocusDirection.Left)
                PadButton.RIGHT -> moveFocus(focusManager, FocusDirection.Right)
                PadButton.CONFIRM -> pressEnter()
                // A hold the screen does not use counts as a tap.
                PadButton.CONFIRM_HELD -> if (!currentOnShortcut(button)) pressEnter()
                PadButton.NORTH_HELD -> if (!currentOnShortcut(button)) currentOnShortcut(PadButton.NORTH)
                PadButton.BACK -> currentOnBack()
                PadButton.NORTH, PadButton.WEST -> currentOnShortcut(button)
            }
        }
    }
}

/** Ticks only when focus actually moved, so pushing against an edge stays silent. */
private fun moveFocus(
    focusManager: FocusManager,
    direction: FocusDirection,
) {
    if (focusManager.moveFocus(direction)) NavigationSound.tick()
}

/** Compose clickables treat Enter on the focused item as a click, so a synthetic Enter is a select. */
private fun pressEnter() {
    val owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().focusOwner ?: return
    val now = System.currentTimeMillis()
    for (id in listOf(KeyEvent.KEY_PRESSED, KeyEvent.KEY_RELEASED)) {
        owner.dispatchEvent(KeyEvent(owner, id, now, 0, KeyEvent.VK_ENTER, KeyEvent.CHAR_UNDEFINED))
    }
}
