package slothstream.tv.input

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** What Triangle, Square and the held buttons do: the screen in front decides. */
class ScreenShortcuts {
    var current: (PadButton) -> Boolean by mutableStateOf({ false })

    /** Returns false when the screen in front has no use for [button]. */
    fun handle(button: PadButton): Boolean = current(button)
}

/** Sets this screen's shortcuts while it is shown. [onShortcut] returns false for a button it does not use. */
@Composable
fun ScreenShortcut(
    shortcuts: ScreenShortcuts,
    key: Any = Unit,
    onShortcut: (PadButton) -> Boolean,
) {
    DisposableEffect(key) {
        shortcuts.current = onShortcut

        // Both screens are composed during a screen change, and the leaving one is disposed after the arriving one
        // has set its shortcuts: it clears only its own.
        onDispose { if (shortcuts.current === onShortcut) shortcuts.current = { false } }
    }
}
