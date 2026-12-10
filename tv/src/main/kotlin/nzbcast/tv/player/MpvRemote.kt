package nzbcast.tv.player

import io.github.carterhudson.mpv.MpvClient
import io.github.carterhudson.mpv.MpvException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import nzbcast.tv.input.PadButton
import java.io.IOException
import java.nio.file.Path
import kotlin.io.path.Path
import kotlin.time.Duration.Companion.seconds

/**
 * Drives a running mpv and its on-screen controls over the JSON IPC socket. Ubuntu's mpv has no SDL gamepad support, so
 * the app keeps reading the controller while mpv is in front and forwards buttons here.
 */
class MpvRemote(
    val socketPath: Path = Path(System.getenv("XDG_RUNTIME_DIR") ?: "/tmp", "nzbcast-mpv.sock"),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** True while mpv is running; set by the launcher. */
    @Volatile
    var active = false

    /** Returns false when no player is running, so the press goes to the UI instead. */
    suspend fun handle(button: PadButton): Boolean {
        if (!active) return false
        // The player has no use for a hold; it is a tap.
        val button = when (button) {
            PadButton.CONFIRM_HELD -> PadButton.CONFIRM
            PadButton.NORTH_HELD -> PadButton.NORTH
            else -> button
        }
        // The controls script (deploy/mpv/scripts/nzbcast_osd) owns what each press does.
        send("script-message-to", "nzbcast_osd", "press", button.name)
        return true
    }

    /** Asks mpv where it is. Null when mpv is not answering (starting, quitting, or between files). */
    suspend fun position(): PlaybackPosition? = connected { mpv ->
        PlaybackPosition(
            positionSeconds = mpv.propertyOrNull("time-pos")?.jsonPrimitive?.doubleOrNull ?: return@connected null,
            durationSeconds = mpv.propertyOrNull("duration")?.jsonPrimitive?.doubleOrNull ?: return@connected null,
        )
    }

    /** The languages of the audio and subtitles playing. A forced subtitle (signs only) counts as subtitles off. */
    suspend fun tracks(): TrackChoice? = connected { mpv ->
        val forced = mpv.propertyOrNull("current-tracks/sub/forced")?.jsonPrimitive?.booleanOrNull == true
        TrackChoice(
            audioLanguage = mpv.propertyOrNull("current-tracks/audio/lang")?.jsonPrimitive?.contentOrNull,
            subtitleLanguage = mpv.propertyOrNull("current-tracks/sub/lang")
                ?.jsonPrimitive
                ?.contentOrNull
                ?.takeIf { !forced },
        )
    }

    /** True when mpv is paused by the viewer; null when mpv is not answering. */
    suspend fun isPaused(): Boolean? = connected { mpv ->
        mpv.propertyOrNull("pause")?.jsonPrimitive?.booleanOrNull
    }

    suspend fun quit() = send("quit")

    /** Runs [command] in mpv. When mpv is starting or just quit, the command is dropped; losing one press is fine. */
    private suspend fun send(vararg command: Any) {
        connected { mpv -> mpv.command(*command) }
    }

    /**
     * Opens a connection to mpv for [block] and closes it after. Null when mpv is not answering: nothing listens on
     * the socket, the connection drops, mpv answers with an error, or it takes longer than two seconds.
     */
    private suspend fun <T> connected(block: suspend (MpvClient) -> T?): T? = withTimeoutOrNull(2.seconds) {
        try {
            MpvClient.connect(
                socket = socketPath,
                dispatcher = ioDispatcher,
            ).use { mpv -> block(mpv) }
        } catch (_: IOException) {
            null
        } catch (_: MpvException) {
            null
        }
    }

    /** Reads property [name]; null when mpv cannot give it right now (no subtitle track, say). */
    private suspend fun MpvClient.propertyOrNull(name: String): JsonElement? = try {
        getProperty(name)
    } catch (_: MpvException) {
        null
    }
}
