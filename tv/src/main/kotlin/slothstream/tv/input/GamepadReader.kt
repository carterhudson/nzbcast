package slothstream.tv.input

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.nio.file.Path
import kotlin.io.path.Path
import kotlin.io.path.exists
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.time.Duration.Companion.seconds

/** Face buttons by position, so they mean the same on every controller (Cross/A is SOUTH, Triangle/Y is NORTH). */
enum class PadButton { UP, DOWN, LEFT, RIGHT, CONFIRM, BACK, NORTH, WEST }

/**
 * Reads every connected gamepad straight from Linux evdev. Matching on the kernel's standard
 * gamepad codes (BTN_SOUTH, hat or BTN_DPAD_*) rather than device names covers most controllers:
 * DualSense, DualShock, Xbox, Switch Pro, 8BitDo.
 */
class GamepadReader(
    private val inputDirectory: Path = Path("/dev/input"),
    private val sysfsDirectory: Path = Path("/sys/class/input"),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** True while another app (Moonlight, mpv) is in front and reads the pad itself. */
    @Volatile
    var paused = false

    fun presses(): Flow<PadButton> = channelFlow {
        val readers = mutableMapOf<String, Job>()
        while (isActive) {
            for (device in gamepadDevices()) {
                if (readers[device]?.isActive == true) continue
                readers[device] = launch(ioDispatcher) {
                    runInterruptible { readDevice(inputDirectory.resolve(device)) { channel.trySendBlocking(it) } }
                }
            }
            // ponytail: polls for hotplug every 2 s; switch to inotify on /dev/input if connect latency matters.
            delay(2.seconds)
        }
    }

    private fun gamepadDevices(): List<String> {
        if (!sysfsDirectory.exists()) return emptyList()
        return sysfsDirectory.listDirectoryEntries("event*").filter { entry ->
            val keyBitmap = entry.resolve("device/capabilities/key")
            keyBitmap.exists() && hasGamepadButtons(keyBitmap.readText())
        }.map { it.name }
    }

    private fun readDevice(
        device: Path,
        onPress: (PadButton) -> Unit,
    ) {
        try {
            FileChannel.open(device).use { channel ->
                val event = ByteBuffer.allocate(Evdev.EVENT_SIZE)
                while (true) {
                    event.clear()
                    while (event.hasRemaining()) {
                        if (channel.read(event) < 0) return
                    }
                    if (paused) continue
                    decodePress(event.array())?.let(onPress)
                }
            }
        } catch (_: IOException) {
            // Controller disconnected or turned off; the hotplug loop reopens it when it returns.
        }
    }
}

/** Codes from linux/input-event-codes.h. */
internal object Evdev {
    const val EVENT_SIZE = 24 // struct input_event on 64-bit: timeval(16) type(2) code(2) value(4)
    const val EV_KEY = 0x01
    const val EV_ABS = 0x03
    const val BTN_SOUTH = 0x130
    const val BTN_EAST = 0x131
    const val BTN_NORTH = 0x133
    const val BTN_WEST = 0x134
    const val BTN_DPAD_UP = 0x220
    const val BTN_DPAD_DOWN = 0x221
    const val BTN_DPAD_LEFT = 0x222
    const val BTN_DPAD_RIGHT = 0x223
    const val ABS_HAT0X = 0x10
    const val ABS_HAT0Y = 0x11
}

/** Decodes one input_event into a button press. Releases, repeats and other events give null. */
internal fun decodePress(event: ByteArray): PadButton? {
    val buffer = ByteBuffer.wrap(event).order(ByteOrder.LITTLE_ENDIAN)
    val type = buffer.getShort(16).toInt() and 0xffff
    val code = buffer.getShort(18).toInt() and 0xffff
    val value = buffer.getInt(20)
    return when (type) {
        Evdev.EV_KEY -> if (value != 1) null else keyPress(code)
        Evdev.EV_ABS -> hatPress(
            code = code,
            value = value,
        )
        else -> null
    }
}

private fun keyPress(code: Int): PadButton? = when (code) {
    Evdev.BTN_SOUTH -> PadButton.CONFIRM
    Evdev.BTN_EAST -> PadButton.BACK
    Evdev.BTN_NORTH -> PadButton.NORTH
    Evdev.BTN_WEST -> PadButton.WEST
    Evdev.BTN_DPAD_UP -> PadButton.UP
    Evdev.BTN_DPAD_DOWN -> PadButton.DOWN
    Evdev.BTN_DPAD_LEFT -> PadButton.LEFT
    Evdev.BTN_DPAD_RIGHT -> PadButton.RIGHT
    else -> null
}

private fun hatPress(
    code: Int,
    value: Int,
): PadButton? = when (code) {
    Evdev.ABS_HAT0X -> if (value < 0) PadButton.LEFT else if (value > 0) PadButton.RIGHT else null
    Evdev.ABS_HAT0Y -> if (value < 0) PadButton.UP else if (value > 0) PadButton.DOWN else null
    else -> null
}

/**
 * True when a sysfs capabilities/key bitmap has BTN_SOUTH. The bitmap is space-separated hex words,
 * most significant first, 64 bits per word on a 64-bit kernel.
 */
internal fun hasGamepadButtons(keyBitmap: String): Boolean {
    val words = keyBitmap.trim().split(" ").reversed()
    val word = words.getOrNull(Evdev.BTN_SOUTH / 64) ?: return false
    return (java.lang.Long.parseUnsignedLong(word, 16) shr (Evdev.BTN_SOUTH % 64)) and 1L == 1L
}
