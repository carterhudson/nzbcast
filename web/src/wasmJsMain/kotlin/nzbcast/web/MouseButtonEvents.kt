package nzbcast.web

import kotlinx.browser.window
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import nzbcast.tv.input.ButtonEvent
import nzbcast.tv.input.PadButton
import org.w3c.dom.AddEventListenerOptions
import org.w3c.dom.events.Event
import org.w3c.dom.events.MouseEvent
import org.w3c.dom.events.WheelEvent
import kotlin.math.abs

/** How far the wheel turns for one step; a notch of a mouse wheel is about 100. */
private const val WHEEL_STEP = 80.0

/** The mouse's side button that browsers use for Back. */
private const val MOUSE_BACK_BUTTON: Short = 3

/**
 * The mouse wheel as D-pad presses, one per notch, since the app moves through its rows by focus rather than by
 * scrolling; and the mouse's back button as Back. Compose never sees the wheel, so nothing scrolls twice.
 */
fun mouseButtonEvents(): Flow<ButtonEvent> = callbackFlow {
    var vertical = 0.0
    var horizontal = 0.0
    val press = { button: PadButton ->
        trySend(ButtonEvent.Down(button))
        trySend(ButtonEvent.Up)
    }
    val onWheel: (Event) -> Unit = { event ->
        val wheel = event.unsafeCast<WheelEvent>()
        event.preventDefault()
        event.stopPropagation()
        // A trackpad sends many small deltas; they add up to whole steps.
        if (abs(wheel.deltaY) >= abs(wheel.deltaX)) vertical += wheel.deltaY else horizontal += wheel.deltaX
        while (abs(vertical) >= WHEEL_STEP) {
            press(if (vertical > 0) PadButton.DOWN else PadButton.UP)
            vertical -= WHEEL_STEP * if (vertical > 0) 1 else -1
        }
        while (abs(horizontal) >= WHEEL_STEP) {
            press(if (horizontal > 0) PadButton.RIGHT else PadButton.LEFT)
            horizontal -= WHEEL_STEP * if (horizontal > 0) 1 else -1
        }
    }
    val onMouseUp: (Event) -> Unit = { event ->
        if (event.unsafeCast<MouseEvent>().button == MOUSE_BACK_BUTTON) {
            event.preventDefault()
            press(PadButton.BACK)
        }
    }
    window.addEventListener("wheel", onWheel, wheelListenerOptions())
    window.addEventListener("mouseup", onMouseUp, true)
    awaitClose {
        window.removeEventListener("wheel", onWheel, true)
        window.removeEventListener("mouseup", onMouseUp, true)
    }
}

/** Not passive, so the wheel can be kept from Compose; browsers make a window's wheel listener passive by default. */
private fun wheelListenerOptions(): AddEventListenerOptions = js("({ capture: true, passive: false })")
