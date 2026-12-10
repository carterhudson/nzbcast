package nzbcast.tv.input

import io.github.carterhudson.gamepad.Button
import io.github.carterhudson.gamepad.GamepadEvent
import io.github.carterhudson.gamepad.Gamepads
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** Reads every connected gamepad through linux-gamepad and turns its buttons into the app's presses. */
class GamepadReader(
    private val gamepads: Gamepads = Gamepads(),
) {
    /** True while another app (Moonlight, mpv) is in front and reads the pad itself. */
    @Volatile
    var paused = false

    private val mutableConnected = MutableStateFlow(true) // assume a pad until the first device scan says otherwise

    /** Whether any gamepad is readable; updated while [presses] is collected. */
    val connected: StateFlow<Boolean> = mutableConnected.asStateFlow()

    /**
     * Button presses from the pads, the keyboard and right clicks: held directions repeat, and Cross (or Space) is a
     * tap or a hold.
     */
    fun presses(): Flow<PadButton> = merge(
        buttonEvents(),
        keyboardButtonEvents(),
        rightClickButtonEvents(),
    ).withGestures()

    private fun buttonEvents(): Flow<ButtonEvent> = channelFlow {
        // The first value is the empty list from before any scan, not a real answer.
        launch { gamepads.connected.drop(1).collect { mutableConnected.value = it.isNotEmpty() } }
        gamepads.events().collect { event ->
            if (paused) return@collect
            event.toButtonEvent()?.let { send(it) }
        }
    }
}

/** The app's button event for a gamepad event; null for buttons the app does not use. */
internal fun GamepadEvent.toButtonEvent(): ButtonEvent? {
    val padButton = when (button) {
        Button.SOUTH -> PadButton.CONFIRM
        Button.EAST -> PadButton.BACK
        Button.NORTH -> PadButton.NORTH
        Button.WEST -> PadButton.WEST
        Button.DPAD_UP -> PadButton.UP
        Button.DPAD_DOWN -> PadButton.DOWN
        Button.DPAD_LEFT -> PadButton.LEFT
        Button.DPAD_RIGHT -> PadButton.RIGHT
        else -> return null
    }
    return when (this) {
        is GamepadEvent.Pressed -> ButtonEvent.Down(padButton)
        is GamepadEvent.Released -> ButtonEvent.Up
    }
}
