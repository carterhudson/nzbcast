package nzbcast.tv.input

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.transformLatest
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Turns edges into presses. Gamepads get no kernel autorepeat, so a held direction repeats here: once after
 * [repeatDelay], then every [repeatInterval], until any release or another press. Cross and Triangle are taps
 * (sent on release) unless held for [holdDelay] (their HELD press, sent while still held). transformLatest cancels
 * the pending repeat or hold on the next edge.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun Flow<PadEdge>.withGestures(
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
