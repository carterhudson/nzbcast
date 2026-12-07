package slothstream.tv.player

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import slothstream.tv.input.PadButton
import java.io.IOException
import java.net.UnixDomainSocketAddress
import java.nio.ByteBuffer
import java.nio.channels.SocketChannel
import java.nio.file.Path
import kotlin.io.path.Path

/**
 * Drives a running mpv over its JSON IPC socket. Ubuntu's mpv has no SDL gamepad support, so
 * the app keeps reading the controller while mpv is in front and forwards buttons here.
 */
class MpvRemote(
    val socketPath: Path = Path(System.getenv("XDG_RUNTIME_DIR") ?: "/tmp", "slothstream-mpv.sock"),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** True while mpv is running; set by the launcher. */
    @Volatile
    var active = false

    /** Returns false when no player is running, so the press goes to the UI instead. */
    suspend fun handle(button: PadButton): Boolean {
        if (!active) return false
        send(playerCommand(button))
        return true
    }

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

internal fun playerCommand(button: PadButton): List<Any> = when (button) {
    PadButton.CONFIRM -> listOf("cycle", "pause")
    PadButton.BACK -> listOf("quit")
    PadButton.LEFT -> listOf("seek", -10)
    PadButton.RIGHT -> listOf("seek", 30)
    PadButton.UP -> listOf("seek", 300)
    PadButton.DOWN -> listOf("seek", -300)
    PadButton.NORTH -> listOf("cycle", "sub")
    PadButton.WEST -> listOf("cycle", "audio")
}
