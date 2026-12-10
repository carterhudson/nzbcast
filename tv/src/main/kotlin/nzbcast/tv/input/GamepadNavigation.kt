package nzbcast.tv.input

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import nzbcast.tv.player.MpvRemote
import java.awt.KeyboardFocusManager
import java.awt.event.KeyEvent
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/** Drives Compose focus from the gamepad: D-pad moves focus, Cross clicks. While mpv plays, presses go to it. */
@Composable
fun GamepadNavigation(
    reader: GamepadReader,
    player: MpvRemote,
    onBack: () -> Unit,
    /** Left with nothing further left to move to: the side menu opens. */
    onLeftEdge: () -> Unit,
    /** Sees each press first, as the open side menu does; true when it used the press. */
    interceptPress: (PadButton) -> Boolean,
    /** Triangle, Square and a held Cross go to the screen in front; returns false when it has no use for them. */
    onShortcut: (PadButton) -> Boolean,
) {
    val focusManager = LocalFocusManager.current
    val currentOnBack by rememberUpdatedState(onBack)
    val currentOnLeftEdge by rememberUpdatedState(onLeftEdge)
    val currentInterceptPress by rememberUpdatedState(interceptPress)
    val currentOnShortcut by rememberUpdatedState(onShortcut)
    LaunchedEffect(reader) {
        withContext(Dispatchers.IO) { NavigationSound.warmUp() }
        var lastLeftMove = TimeSource.Monotonic.markNow() - LEFT_HOLD_GAP
        reader.presses().collect { button ->
            if (player.handle(button)) return@collect
            if (currentInterceptPress(button)) return@collect
            when (button) {
                PadButton.UP -> moveFocus(focusManager, FocusDirection.Up)
                PadButton.DOWN -> moveFocus(focusManager, FocusDirection.Down)
                PadButton.LEFT -> when {
                    moveFocus(focusManager, FocusDirection.Left) -> lastLeftMove = TimeSource.Monotonic.markNow()
                    // A held Left stops at the edge; only a fresh press crosses it.
                    lastLeftMove.elapsedNow() > LEFT_HOLD_GAP -> currentOnLeftEdge()
                }
                PadButton.RIGHT -> moveFocus(focusManager, FocusDirection.Right)
                PadButton.CONFIRM -> pressEnter()
                // A hold the screen does not use counts as a tap.
                PadButton.CONFIRM_HELD -> if (!currentOnShortcut(button)) pressEnter()
                PadButton.NORTH_HELD -> if (!currentOnShortcut(button)) { val _ = currentOnShortcut(PadButton.NORTH) }
                PadButton.BACK -> currentOnBack()
                PadButton.NORTH, PadButton.WEST -> { val _ = currentOnShortcut(button) }
            }
        }
    }
}

/**
 * Presses closer than this to a Left that moved focus count as one hold: repeats come every 110 ms after a 400 ms
 * wait. ponytail: a timing guess, as the reader does not mark repeats; mark them there if a quick tap gets eaten.
 */
private val LEFT_HOLD_GAP = 450.milliseconds

/** Ticks only when focus actually moved, so pushing against an edge stays silent. */
private fun moveFocus(
    focusManager: FocusManager,
    direction: FocusDirection,
): Boolean = focusManager.moveFocus(direction).also { moved -> if (moved) NavigationSound.tick() }

/** Compose clickables treat Enter on the focused item as a click, so a synthetic Enter is a select. */
private fun pressEnter() {
    val owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().focusOwner ?: return
    val now = System.currentTimeMillis()
    for (id in listOf(KeyEvent.KEY_PRESSED, KeyEvent.KEY_RELEASED)) {
        owner.dispatchEvent(KeyEvent(owner, id, now, 0, KeyEvent.VK_ENTER, KeyEvent.CHAR_UNDEFINED))
    }
}
