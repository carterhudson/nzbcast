package nzbcast.web

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import nzbcast.tv.input.ButtonEvent
import nzbcast.tv.input.PadButton
import kotlin.time.Duration.Companion.milliseconds

/** Buttons by their index in the Gamepad API's standard layout, which every common controller reports. */
private val GAMEPAD_BUTTONS = mapOf(
    0 to PadButton.CONFIRM, // Cross, A
    1 to PadButton.BACK, // Circle, B
    2 to PadButton.WEST, // Square, X
    3 to PadButton.NORTH, // Triangle, Y
    12 to PadButton.UP,
    13 to PadButton.DOWN,
    14 to PadButton.LEFT,
    15 to PadButton.RIGHT,
)

/**
 * Every connected controller's buttons as button events. The Gamepad API has no events for buttons, so this asks it
 * about 60 times a second. Browsers report a controller only after one of its buttons is pressed on the page.
 */
fun gamepadButtonEvents(): Flow<ButtonEvent> = flow {
    var held = emptySet<Int>()
    while (true) {
        val pressed = pressedGamepadButtons().split(',').mapNotNull { it.toIntOrNull() }.toSet()
        (pressed - held).forEach { index -> GAMEPAD_BUTTONS[index]?.let { emit(ButtonEvent.Down(it)) } }
        if ((held - pressed).any { it in GAMEPAD_BUTTONS }) emit(ButtonEvent.Up)
        held = pressed
        delay(16.milliseconds)
    }
}

/** The indexes of the buttons held down on any controller, comma separated. */
private fun pressedGamepadButtons(): String = js(
    """
    Array.from(navigator.getGamepads ? navigator.getGamepads() : [])
        .filter(pad => pad)
        .flatMap(pad => pad.buttons.map((button, index) => button.pressed ? index : -1))
        .filter(index => index >= 0)
        .join(',')
    """,
)
