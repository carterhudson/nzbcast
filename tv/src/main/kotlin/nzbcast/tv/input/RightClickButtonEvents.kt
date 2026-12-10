package nzbcast.tv.input

import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.awt.AWTEvent
import java.awt.Toolkit
import java.awt.event.AWTEventListener
import java.awt.event.MouseEvent

/** A right click, at the box or over VNC, as the pad's Back button, so it goes back wherever Back does. */
internal fun rightClickButtonEvents(): Flow<ButtonEvent> = callbackFlow {
    val listener = AWTEventListener { event ->
        if (event !is MouseEvent || event.button != MouseEvent.BUTTON3) return@AWTEventListener
        when (event.id) {
            MouseEvent.MOUSE_PRESSED -> trySend(ButtonEvent.Down(PadButton.BACK))
            MouseEvent.MOUSE_RELEASED -> trySend(ButtonEvent.Up)
        }
    }
    val toolkit = Toolkit.getDefaultToolkit()
    toolkit.addAWTEventListener(
        listener,
        AWTEvent.MOUSE_EVENT_MASK,
    )
    awaitClose { toolkit.removeAWTEventListener(listener) }
}
