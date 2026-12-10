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
            expected = ButtonEvent.Down(PadButton.CONFIRM),
            actual = GamepadEvent.Pressed(gamepad = pad, button = Button.SOUTH).toButtonEvent(),
        )
        assertEquals(
            expected = ButtonEvent.Down(PadButton.UP),
            actual = GamepadEvent.Pressed(gamepad = pad, button = Button.DPAD_UP).toButtonEvent(),
        )
        assertEquals(
            expected = ButtonEvent.Up,
            actual = GamepadEvent.Released(gamepad = pad, button = Button.SOUTH).toButtonEvent(),
        )
    }

    @Test
    fun unusedButtonsAreIgnored() {
        assertNull(GamepadEvent.Pressed(gamepad = pad, button = Button.LEFT_SHOULDER).toButtonEvent())
        assertNull(GamepadEvent.Released(gamepad = pad, button = Button.LEFT_SHOULDER).toButtonEvent())
    }

    @Test
    fun heldDirectionRepeatsUntilReleased() = runTest {
        val events = flow {
            emit(ButtonEvent.Down(PadButton.RIGHT))
            delay(1_000) // 400 ms initial delay, then repeats at 400, 510, 620, 730, 840, 950
            emit(ButtonEvent.Up)
            delay(1_000)
        }
        assertEquals(
            expected = 7,
            actual = events.withGestures().toList().size,
        )
    }

    @Test
    fun crossTapConfirmsOnRelease() = runTest {
        val events = flow {
            emit(ButtonEvent.Down(PadButton.CONFIRM))
            delay(100)
            emit(ButtonEvent.Up)
            delay(1_000)
        }
        assertEquals(
            expected = listOf(PadButton.CONFIRM),
            actual = events.withGestures().toList(),
        )
    }

    @Test
    fun crossHoldGivesOneHeldPressAndNoTap() = runTest {
        val events = flow {
            emit(ButtonEvent.Down(PadButton.CONFIRM))
            delay(1_000)
            emit(ButtonEvent.Up)
        }
        assertEquals(
            expected = listOf(PadButton.CONFIRM_HELD),
            actual = events.withGestures().toList(),
        )
    }

    @Test
    fun triangleTapsOnReleaseAndHoldsLikeCross() = runTest {
        val events = flow {
            emit(ButtonEvent.Down(PadButton.NORTH))
            delay(100)
            emit(ButtonEvent.Up)
            emit(ButtonEvent.Down(PadButton.NORTH))
            delay(1_000)
            emit(ButtonEvent.Up)
        }
        assertEquals(
            expected = listOf(PadButton.NORTH, PadButton.NORTH_HELD),
            actual = events.withGestures().toList(),
        )
    }
}
