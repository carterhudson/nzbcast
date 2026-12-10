package nzbcast.tv.input

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.flow.Flow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/** Drives Compose focus from the pad's [presses]: the D-pad moves focus, Cross clicks. */
@Composable
fun GamepadNavigation(
    presses: Flow<PadButton>,
    /** Clicks the focused item; each platform has its own way to send it a select. */
    pressConfirm: () -> Unit,
    /** Focus moved, as the TV's tick sound marks. */
    onFocusMoved: () -> Unit,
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
    val currentPressConfirm by rememberUpdatedState(pressConfirm)
    val currentOnFocusMoved by rememberUpdatedState(onFocusMoved)
    val moveFocus: (FocusDirection) -> Boolean = { direction ->
        // Only a real move counts, so pushing against an edge stays silent.
        focusManager.moveFocus(direction).also { moved -> if (moved) currentOnFocusMoved() }
    }
    LaunchedEffect(presses) {
        var lastLeftMove = TimeSource.Monotonic.markNow() - LEFT_HOLD_GAP
        presses.collect { button ->
            if (currentInterceptPress(button)) return@collect
            when (button) {
                PadButton.UP -> { val _ = moveFocus(FocusDirection.Up) }
                PadButton.DOWN -> { val _ = moveFocus(FocusDirection.Down) }
                PadButton.LEFT -> when {
                    moveFocus(FocusDirection.Left) -> lastLeftMove = TimeSource.Monotonic.markNow()
                    // A held Left stops at the edge; only a fresh press crosses it.
                    lastLeftMove.elapsedNow() > LEFT_HOLD_GAP -> currentOnLeftEdge()
                }
                PadButton.RIGHT -> { val _ = moveFocus(FocusDirection.Right) }
                PadButton.CONFIRM -> currentPressConfirm()
                // A hold the screen does not use counts as a tap.
                PadButton.CONFIRM_HELD -> if (!currentOnShortcut(button)) currentPressConfirm()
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
