package slothstream.tv.input

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GamepadDecodingTest {
    private fun event(
        type: Int,
        code: Int,
        value: Int,
    ): ByteArray = ByteBuffer.allocate(Evdev.EVENT_SIZE).order(ByteOrder.LITTLE_ENDIAN)
        .putShort(16, type.toShort())
        .putShort(18, code.toShort())
        .putInt(20, value)
        .array()

    @Test
    fun crossPressIsConfirmAndKernelRepeatIsIgnored() {
        assertEquals(
            expected = PadEdge.Pressed(PadButton.CONFIRM),
            actual = decodeEdge(event(type = Evdev.EV_KEY, code = Evdev.BTN_SOUTH, value = 1)),
        )
        assertEquals(expected = PadEdge.Released, actual = decodeEdge(event(type = Evdev.EV_KEY, code = Evdev.BTN_SOUTH, value = 0)))
        assertNull(decodeEdge(event(type = Evdev.EV_KEY, code = Evdev.BTN_SOUTH, value = 2)))
    }

    @Test
    fun hatAndDpadButtonsBothGiveDirections() {
        assertEquals(
            expected = PadEdge.Pressed(PadButton.UP),
            actual = decodeEdge(event(type = Evdev.EV_ABS, code = Evdev.ABS_HAT0Y, value = -1)),
        )
        assertEquals(
            expected = PadEdge.Pressed(PadButton.RIGHT),
            actual = decodeEdge(event(type = Evdev.EV_ABS, code = Evdev.ABS_HAT0X, value = 1)),
        )
        assertEquals(expected = PadEdge.Released, actual = decodeEdge(event(type = Evdev.EV_ABS, code = Evdev.ABS_HAT0X, value = 0)))
        assertEquals(
            expected = PadEdge.Pressed(PadButton.LEFT),
            actual = decodeEdge(event(type = Evdev.EV_KEY, code = Evdev.BTN_DPAD_LEFT, value = 1)),
        )
    }

    @Test
    fun keyBitmapDetectsGamepads() {
        // DualSense: BTN_SOUTH (bit 0x130 = word 4, bit 48) is set.
        assertTrue(hasGamepadButtons("3fff000000000000 0 0 0 0"))
        // Touchpad: BTN_LEFT and BTN_TOUCH only, no BTN_SOUTH.
        assertFalse(hasGamepadButtons("2420 0 0 0 0 0"))
        assertFalse(hasGamepadButtons("0"))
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
