package slothstream.tv.input

import java.nio.ByteBuffer
import java.nio.ByteOrder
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
    fun crossPressIsConfirmAndReleaseIsIgnored() {
        assertEquals(
            expected = PadButton.CONFIRM,
            actual = decodePress(event(type = Evdev.EV_KEY, code = Evdev.BTN_SOUTH, value = 1)),
        )
        assertNull(decodePress(event(type = Evdev.EV_KEY, code = Evdev.BTN_SOUTH, value = 0)))
    }

    @Test
    fun hatAndDpadButtonsBothGiveDirections() {
        assertEquals(
            expected = PadButton.UP,
            actual = decodePress(event(type = Evdev.EV_ABS, code = Evdev.ABS_HAT0Y, value = -1)),
        )
        assertEquals(
            expected = PadButton.RIGHT,
            actual = decodePress(event(type = Evdev.EV_ABS, code = Evdev.ABS_HAT0X, value = 1)),
        )
        assertNull(decodePress(event(type = Evdev.EV_ABS, code = Evdev.ABS_HAT0X, value = 0)))
        assertEquals(
            expected = PadButton.LEFT,
            actual = decodePress(event(type = Evdev.EV_KEY, code = Evdev.BTN_DPAD_LEFT, value = 1)),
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
}
