package nzbcast.tv.moonlight

import io.github.carterhudson.gamestream.GameStreamHost
import io.github.carterhudson.gamestream.MoonlightQtConfig
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.security.GeneralSecurityException
import org.jetbrains.skia.Image

/**
 * Talks to the paired PC the way Moonlight's own menus do: over HTTPS, presenting the client certificate Moonlight
 * saved in [MoonlightSettings.file] when it paired. Only that connection tells which app is running; plain HTTP
 * always reports none.
 */
class PairedHost(
    private val settings: MoonlightSettings = MoonlightSettings(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** The ID of the app the PC is running; null when none is, or the PC cannot be asked. */
    suspend fun runningAppId(): Int? = ask { serverInfo().currentGameId }

    /** Closes the running app on the PC, as Moonlight's Quit session does; false when the PC did not confirm. */
    suspend fun quitRunningApp(): Boolean = ask { quit() } ?: false

    /** The paired PC's name; null until Moonlight has paired with one. */
    fun hostName(): String? = settings.hostName()

    /** The apps [host] offers, minus the ones hidden in Moonlight; null when the PC cannot be reached. */
    suspend fun apps(host: String): List<GameApp>? {
        val hidden = config()?.hiddenAppIds.orEmpty()
        return ask { apps() }
            ?.filter { it.id !in hidden }
            ?.map { app ->
                GameApp(
                    host = host,
                    id = app.id,
                    name = app.name,
                )
            }
    }

    /** The box art the PC stores for [app]; null when it has none or cannot be reached. */
    suspend fun boxArt(app: GameApp): ImageBitmap? {
        val bytes = ask { boxArt(app.id) } ?: return null
        return withContext(ioDispatcher) {
            runCatching { Image.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull()
        }
    }

    /** Runs [request] against the paired PC; null when Moonlight has not paired or the PC does not answer. */
    private suspend fun <T> ask(request: suspend GameStreamHost.() -> T): T? = try {
        host()?.request()
    } catch (_: IOException) {
        null // includes GameStreamException: the PC answered with an error, for example 401 when not paired
    }

    private suspend fun config(): MoonlightQtConfig? = withContext(ioDispatcher) {
        MoonlightQtConfig.read(settings.file.toPath())
    }

    private suspend fun host(): GameStreamHost? = withContext(ioDispatcher) {
        try {
            config()?.let { config ->
                GameStreamHost(
                    address = config.address,
                    httpsPort = config.httpsPort,
                    clientCertificatePem = config.clientCertificatePem,
                    clientKeyPem = config.clientKeyPem,
                    serverCertificatePem = config.serverCertificatePem,
                    ioDispatcher = ioDispatcher,
                )
            }
        } catch (_: GeneralSecurityException) {
            null // a damaged Moonlight.conf: no pairing to speak with
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
