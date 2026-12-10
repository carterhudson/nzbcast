package nzbcast.tv.moonlight

import io.github.carterhudson.gamestream.GameStreamHost
import io.github.carterhudson.gamestream.MoonlightQtConfig
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.security.GeneralSecurityException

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

    /** Runs [request] against the paired PC; null when Moonlight has not paired or the PC does not answer. */
    private suspend fun <T> ask(request: suspend GameStreamHost.() -> T): T? = try {
        host()?.request()
    } catch (_: IOException) {
        null // includes GameStreamException: the PC answered with an error, for example 401 when not paired
    }

    private suspend fun host(): GameStreamHost? = withContext(ioDispatcher) {
        try {
            MoonlightQtConfig.read(settings.file.toPath())?.let { config ->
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
