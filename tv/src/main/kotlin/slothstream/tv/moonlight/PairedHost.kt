package slothstream.tv.moonlight

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import java.io.IOException
import java.net.URI
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.KeyStore
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager

private val CURRENT_GAME = Regex("<currentgame>(\\d+)</currentgame>")

/** Sunshine waits for the app to close before it answers a quit. */
private const val QUIT_TIMEOUT_MS = 20_000
private const val TIMEOUT_MS = 3_000

/**
 * Talks to the paired PC the way Moonlight's own menus do: over HTTPS, presenting the client certificate Moonlight
 * saved when it paired. Only that connection tells which app is running; plain HTTP always reports none.
 */
class PairedHost(
    private val settings: MoonlightSettings = MoonlightSettings(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** The ID of the app the PC is running; null when none is, or the PC cannot be asked. */
    suspend fun runningAppId(): Int? = runInterruptible(ioDispatcher) {
        request(
            path = "serverinfo",
            timeoutMs = TIMEOUT_MS,
        )?.let { CURRENT_GAME.find(it)?.groupValues?.get(1)?.toIntOrNull() }?.takeIf { it != 0 }
    }

    /** Closes the running app on the PC, as Moonlight's Quit session does; false when the PC did not confirm. */
    suspend fun quitRunningApp(): Boolean = runInterruptible(ioDispatcher) {
        request(
            path = "cancel",
            timeoutMs = QUIT_TIMEOUT_MS,
        ) != null
    }

    private fun request(path: String, timeoutMs: Int): String? {
        val address = settings.hostHttpsAddress() ?: return null
        val context = sslContext() ?: return null
        val connection = URI("https://$address/$path?uniqueid=0123456789ABCDEF").toURL()
            .openConnection() as HttpsURLConnection
        connection.sslSocketFactory = context.socketFactory
        // The PC's certificate is pinned in sslContext(); it names no host, so the name check cannot apply.
        connection.setHostnameVerifier { _, _ -> true }
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = timeoutMs
        return try {
            connection.inputStream.bufferedReader().use { it.readText() }
        } catch (_: IOException) {
            null
        } finally {
            connection.disconnect()
        }
    }

    private fun sslContext(): SSLContext? = try {
        buildSslContext()
    } catch (_: GeneralSecurityException) {
        null // a damaged Moonlight.conf: no pairing to speak with
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun buildSslContext(): SSLContext? {
        val clientCertificate = settings.clientCertificate()?.toCertificate() ?: return null
        val clientKey = settings.clientKey() ?: return null
        val hostCertificate = settings.hostCertificate()?.toCertificate() ?: return null
        val keyStore = KeyStore.getInstance("PKCS12").apply {
            load(null, null)
            setKeyEntry(
                "client",
                KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(clientKey.pemBody())),
                CharArray(0),
                arrayOf(clientCertificate),
            )
        }
        val keyManagers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
            .apply { init(keyStore, CharArray(0)) }
            .keyManagers
        return SSLContext.getInstance("TLS").apply {
            init(keyManagers, arrayOf(PinnedTrust(hostCertificate)), null)
        }
    }
}

/** Trusts the one certificate Moonlight pinned for the PC, and nothing else. */
private class PinnedTrust(private val pinned: X509Certificate) : X509TrustManager {
    override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {
        if (chain.firstOrNull() != pinned) throw CertificateException("Not the paired PC's certificate")
    }

    override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) =
        throw CertificateException("Client side only")

    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
}

private fun String.toCertificate(): X509Certificate =
    CertificateFactory.getInstance("X.509").generateCertificate(byteInputStream()) as X509Certificate

private fun String.pemBody(): ByteArray =
    Base64.getMimeDecoder().decode(lines().filterNot { it.startsWith("-----") }.joinToString(""))
