package nzbcast.tv.input

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import java.awt.AWTEvent
import java.awt.Toolkit
import java.awt.event.AWTEventListener
import java.awt.event.MouseEvent

/**
 * A right click, at the box or over VNC, goes back. The keyboard's keys come in through the pad
 * (keyboardButtonEvents).
 */
@Composable
fun RightClickBack(onBack: () -> Unit) {
    val currentOnBack by rememberUpdatedState(onBack)

    DisposableEffect(Unit) {
        val listener = AWTEventListener { event ->
            val rightClick = event is MouseEvent &&
                event.id == MouseEvent.MOUSE_PRESSED &&
                event.button == MouseEvent.BUTTON3
            if (rightClick) currentOnBack()
        }

        val toolkit = Toolkit.getDefaultToolkit()
        toolkit.addAWTEventListener(
            listener,
            AWTEvent.MOUSE_EVENT_MASK,
        )
        onDispose { toolkit.removeAWTEventListener(listener) }
    }
}
