package slothstream.tv.player

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.nio.channels.Channels
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlin.time.Duration.Companion.seconds
import slothstream.tv.input.PadButton
import java.io.IOException
import java.net.UnixDomainSocketAddress
import java.nio.ByteBuffer
import java.nio.channels.SocketChannel
import java.nio.file.Path
import kotlin.io.path.Path

/**
 * Drives a running mpv and its uosc controls over the JSON IPC socket. Ubuntu's mpv has no SDL gamepad support, so
 * the app keeps reading the controller while mpv is in front and forwards buttons here.
 */
class MpvRemote(
    val socketPath: Path = Path(System.getenv("XDG_RUNTIME_DIR") ?: "/tmp", "slothstream-mpv.sock"),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** True while mpv is running; set by the launcher. A new player starts with no menu open. */
    @Volatile
    var active = false
        set(value) {
            field = value
            menuOpen = false
        }

    // ponytail: tracks uosc's menu from our own presses; read user-data/uosc/menu over IPC if this drifts.
    @Volatile
    private var menuOpen = false

    /** Returns false when no player is running, so the press goes to the UI instead. */
    suspend fun handle(button: PadButton): Boolean {
        if (!active) return false
        // The player has no use for a hold; it is a tap.
        val button = when (button) {
            PadButton.CONFIRM_HELD -> PadButton.CONFIRM
            PadButton.NORTH_HELD -> PadButton.NORTH
            else -> button
        }
        playerCommands(
            button = button,
            menuOpen = menuOpen,
        ).forEach { send(it) }
        menuOpen = menuOpenAfter(
            button = button,
            menuOpen = menuOpen,
        )
        return true
    }

    /** Asks mpv where it is. Null when mpv is not answering (starting, quitting, or between files). */
    suspend fun position(): PlaybackPosition? {
        val answers = properties(listOf("time-pos", "duration")) ?: return null
        return PlaybackPosition(
            positionSeconds = answers["time-pos"]?.jsonPrimitive?.doubleOrNull ?: return null,
            durationSeconds = answers["duration"]?.jsonPrimitive?.doubleOrNull ?: return null,
        )
    }

    /** The languages of the audio and subtitles playing. A forced subtitle (signs only) counts as subtitles off. */
    suspend fun tracks(): TrackChoice? {
        val answers = properties(
            listOf(
                "current-tracks/audio/lang",
                "current-tracks/sub/lang",
                "current-tracks/sub/forced",
            ),
        ) ?: return null
        val forced = answers["current-tracks/sub/forced"]?.jsonPrimitive?.booleanOrNull == true
        return TrackChoice(
            audioLanguage = answers["current-tracks/audio/lang"]?.jsonPrimitive?.contentOrNull,
            subtitleLanguage = answers["current-tracks/sub/lang"]?.jsonPrimitive?.contentOrNull?.takeIf { !forced },
        )
    }

    /**
     * Reads [names] from mpv in one connection. A property mpv cannot give (no subtitle track) maps to null; the
     * whole answer is null when mpv is not answering.
     */
    private suspend fun properties(names: List<String>): Map<String, JsonElement?>? = withContext(ioDispatcher) {
        withTimeoutOrNull(2.seconds) {
            runInterruptible {
                try {
                    SocketChannel.open(UnixDomainSocketAddress.of(socketPath)).use { channel ->
                        val requests = names.mapIndexed { index, property ->
                            """{"command":["get_property","$property"],"request_id":${index + 1}}"""
                        }
                        channel.write(ByteBuffer.wrap((requests.joinToString("\n") + "\n").toByteArray()))
                        val reader = Channels.newInputStream(channel).bufferedReader()
                        val answers = mutableMapOf<String, JsonElement?>()
                        // mpv interleaves event lines with replies; keep reading until every reply arrives.
                        while (answers.size < names.size) {
                            val reply = Json.parseToJsonElement(reader.readLine() ?: return@use null).jsonObject
                            val requestId = reply["request_id"]?.jsonPrimitive?.intOrNull ?: continue
                            answers[names[requestId - 1]] = reply["data"]?.takeIf { it !is JsonNull }
                        }
                        answers
                    }
                } catch (_: IOException) {
                    null
                }
            }
        }
    }

    /** True when mpv is paused by the viewer; null when mpv is not answering. */
    suspend fun isPaused(): Boolean? = properties(listOf("pause"))
        ?.get("pause")
        ?.jsonPrimitive
        ?.booleanOrNull

    suspend fun quit() = send(listOf("quit"))

    private suspend fun send(command: List<Any>) = withContext(ioDispatcher) {
        val message = buildJsonObject {
            put("command", JsonArray(command.map { if (it is Number) JsonPrimitive(it) else JsonPrimitive(it.toString()) }))
        }.toString() + "\n"
        try {
            SocketChannel.open(UnixDomainSocketAddress.of(socketPath)).use { channel ->
                channel.write(ByteBuffer.wrap(message.toByteArray()))
            }
        } catch (_: IOException) {
            // mpv is starting or just quit; dropping one press is fine.
        }
    }
}

private val FLASH_TIMELINE = listOf("script-binding", "uosc/flash-timeline")
private val FLASH_VOLUME = listOf("script-binding", "uosc/flash-volume")

/** mpv commands for a press. With a uosc menu open, presses become the keys uosc's menus listen for. */
internal fun playerCommands(
    button: PadButton,
    menuOpen: Boolean,
): List<List<Any>> {
    if (menuOpen) {
        val key = when (button) {
            PadButton.UP -> "UP"
            PadButton.DOWN -> "DOWN"
            PadButton.LEFT -> "LEFT"
            PadButton.RIGHT -> "RIGHT"
            PadButton.CONFIRM, PadButton.CONFIRM_HELD -> "ENTER"
            PadButton.BACK, PadButton.NORTH, PadButton.NORTH_HELD, PadButton.WEST -> "ESC"
        }
        return listOf(listOf("keypress", key))
    }
    return when (button) {
        PadButton.CONFIRM, PadButton.CONFIRM_HELD -> listOf(listOf("cycle", "pause"), FLASH_TIMELINE)
        PadButton.BACK -> listOf(listOf("quit"))
        PadButton.LEFT -> listOf(listOf("seek", -10), FLASH_TIMELINE)
        PadButton.RIGHT -> listOf(listOf("seek", 30), FLASH_TIMELINE)
        PadButton.UP -> listOf(listOf("add", "volume", 5), FLASH_VOLUME)
        PadButton.DOWN -> listOf(listOf("add", "volume", -5), FLASH_VOLUME)
        PadButton.NORTH, PadButton.NORTH_HELD -> listOf(listOf("script-binding", "uosc/subtitles"))
        PadButton.WEST -> listOf(listOf("script-binding", "uosc/audio"))
    }
}

/** Triangle and Square open a menu; selecting (Cross) or backing out closes it. */
internal fun menuOpenAfter(
    button: PadButton,
    menuOpen: Boolean,
): Boolean = when (button) {
    PadButton.NORTH, PadButton.NORTH_HELD, PadButton.WEST -> !menuOpen
    PadButton.CONFIRM, PadButton.CONFIRM_HELD, PadButton.BACK -> false
    else -> menuOpen
}
