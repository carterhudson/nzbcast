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
     * Button presses from the pads and the keyboard: held directions repeat, and Cross (or Space) is either a tap or
     * a hold.
     */
    fun presses(): Flow<PadButton> = merge(
        edges(),
        keyboardEdges(),
    ).withGestures()

    private fun edges(): Flow<PadEdge> = channelFlow {
        // The first value is the empty list from before any scan, not a real answer.
        launch { gamepads.connected.drop(1).collect { mutableConnected.value = it.isNotEmpty() } }
        gamepads.events().collect { event ->
            if (paused) return@collect
            event.toPadEdge()?.let { send(it) }
        }
    }
}

/** The app's edge for a gamepad event; null for buttons the app does not use. */
internal fun GamepadEvent.toPadEdge(): PadEdge? {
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
        is GamepadEvent.Pressed -> PadEdge.Pressed(padButton)
        is GamepadEvent.Released -> PadEdge.Released
    }
}

/**
 * Turns edges into presses. Gamepads get no kernel autorepeat, so a held direction repeats here: once after
 * [repeatDelay], then every [repeatInterval], until any release or another press. Cross and Triangle are taps
 * (sent on release) unless held for [holdDelay] (their HELD press, sent while still held). transformLatest cancels
 * the pending repeat or hold on the next edge.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun Flow<PadEdge>.withGestures(
    repeatDelay: Duration = 400.milliseconds,
    repeatInterval: Duration = 110.milliseconds,
    holdDelay: Duration = 500.milliseconds,
): Flow<PadButton> {
    var tapPending: PadButton? = null // a holdable button is down and has not yet counted as a hold
    return transformLatest { edge ->
        if (edge !is PadEdge.Pressed) {
            tapPending?.let { emit(it) }
            tapPending = null
            return@transformLatest
        }
        tapPending = null
        val held = HOLDS[edge.button]
        if (held != null) {
            tapPending = edge.button
            delay(holdDelay)
            tapPending = null
            emit(held)
            return@transformLatest
        }
        emit(edge.button)
        if (edge.button !in DIRECTIONS) return@transformLatest
        delay(repeatDelay)
        while (true) {
            emit(edge.button)
            delay(repeatInterval)
        }
    }
}

private val DIRECTIONS = setOf(PadButton.UP, PadButton.DOWN, PadButton.LEFT, PadButton.RIGHT)

/** Buttons with a hold gesture, and the press a hold sends. */
private val HOLDS = mapOf(
    PadButton.CONFIRM to PadButton.CONFIRM_HELD,
    PadButton.NORTH to PadButton.NORTH_HELD,
)
