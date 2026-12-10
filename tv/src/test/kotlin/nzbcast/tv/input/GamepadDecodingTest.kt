package nzbcast.tv.input

import io.github.carterhudson.gamepad.Button
import io.github.carterhudson.gamepad.Gamepad
import io.github.carterhudson.gamepad.GamepadEvent
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GamepadDecodingTest {
    private val pad = Gamepad(id = "event0", name = "DualSense")

    @Test
    fun faceButtonsAndDpadMapToPresses() {
        assertEquals(
            expected = PadEdge.Pressed(PadButton.CONFIRM),
            actual = GamepadEvent.Pressed(gamepad = pad, button = Button.SOUTH).toPadEdge(),
        )
        assertEquals(
            expected = PadEdge.Pressed(PadButton.UP),
            actual = GamepadEvent.Pressed(gamepad = pad, button = Button.DPAD_UP).toPadEdge(),
        )
        assertEquals(
            expected = PadEdge.Released,
            actual = GamepadEvent.Released(gamepad = pad, button = Button.SOUTH).toPadEdge(),
        )
    }

    @Test
    fun unusedButtonsAreIgnored() {
        assertNull(GamepadEvent.Pressed(gamepad = pad, button = Button.LEFT_SHOULDER).toPadEdge())
        assertNull(GamepadEvent.Released(gamepad = pad, button = Button.LEFT_SHOULDER).toPadEdge())
    }

    @Test
    fun heldDirectionRepeatsUntilReleased() = runTest {
        val edges = flow {
            emit(PadEdge.Pressed(PadButton.RIGHT))
            delay(1_000) // 400 ms initial delay, then repeats at 400, 510, 620, 730, 840, 950
            emit(PadEdge.Released)
            delay(1_000)
        }
        assertEquals(
            expected = 7,
            actual = edges.withGestures().toList().size,
        )
    }

    @Test
    fun crossTapConfirmsOnRelease() = runTest {
        val edges = flow {
            emit(PadEdge.Pressed(PadButton.CONFIRM))
            delay(100)
            emit(PadEdge.Released)
            delay(1_000)
        }
        assertEquals(
            expected = listOf(PadButton.CONFIRM),
            actual = edges.withGestures().toList(),
        )
    }

    @Test
    fun crossHoldGivesOneHeldPressAndNoTap() = runTest {
        val edges = flow {
            emit(PadEdge.Pressed(PadButton.CONFIRM))
            delay(1_000)
            emit(PadEdge.Released)
        }
        assertEquals(
            expected = listOf(PadButton.CONFIRM_HELD),
            actual = edges.withGestures().toList(),
        )
    }

    @Test
    fun triangleTapsOnReleaseAndHoldsLikeCross() = runTest {
        val edges = flow {
            emit(PadEdge.Pressed(PadButton.NORTH))
            delay(100)
            emit(PadEdge.Released)
            emit(PadEdge.Pressed(PadButton.NORTH))
            delay(1_000)
            emit(PadEdge.Released)
        }
        assertEquals(
            expected = listOf(PadButton.NORTH, PadButton.NORTH_HELD),
            actual = edges.withGestures().toList(),
        )
    }
}
