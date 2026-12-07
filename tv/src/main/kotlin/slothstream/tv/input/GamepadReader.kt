package slothstream.tv.input

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.transformLatest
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
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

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
        val readers = mutableMapOf<String, Job>()
        while (isActive) {
            for (device in gamepadDevices()) {
                if (readers[device]?.isActive == true) continue
                readers[device] = launch(ioDispatcher) {
                    runInterruptible { readDevice(inputDirectory.resolve(device)) { channel.trySendBlocking(it) } }
                }
            }
            mutableConnected.value = readers.values.any { it.isActive }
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
        onEdge: (PadEdge) -> Unit,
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
                    decodeEdge(event.array())?.let(onEdge)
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

/** Decodes one input_event into a press or release. Kernel key repeats and unrelated events give null. */
internal fun decodeEdge(event: ByteArray): PadEdge? {
    val buffer = ByteBuffer.wrap(event).order(ByteOrder.LITTLE_ENDIAN)
    val type = buffer.getShort(16).toInt() and 0xffff
    val code = buffer.getShort(18).toInt() and 0xffff
    val value = buffer.getInt(20)
    return when (type) {
        Evdev.EV_KEY -> keyPress(code)?.let { button ->
            when (value) {
                1 -> PadEdge.Pressed(button)
                0 -> PadEdge.Released
                else -> null
            }
        }
        Evdev.EV_ABS -> when {
            code != Evdev.ABS_HAT0X && code != Evdev.ABS_HAT0Y -> null
            value == 0 -> PadEdge.Released
            else -> hatPress(
                code = code,
                value = value,
            )?.let { PadEdge.Pressed(it) }
        }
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

private val DIRECTIONS = setOf(PadButton.UP, PadButton.DOWN, PadButton.LEFT, PadButton.RIGHT)

/** Buttons with a hold gesture, and the press a hold sends. */
private val HOLDS = mapOf(
    PadButton.CONFIRM to PadButton.CONFIRM_HELD,
    PadButton.NORTH to PadButton.NORTH_HELD,
)
