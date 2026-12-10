package nzbcast.tv.moonlight

import io.github.carterhudson.gamestream.MoonlightQtConfig
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class MoonlightSettingsTest {
    @Test
    fun `writes quality under general and keeps everything else`() {
        val file = File.createTempFile("Moonlight", ".conf").apply {
            writeText("[General]\nuniqueid=abc\nbitrate=1\n[hosts]\n1\\apps\\1\\name=Blue Prince\n")
            deleteOnExit()
        }
        val settings = MoonlightSettings(file)
        val quality = StreamQuality(width = 3840, height = 2160, fps = 60, bitrateKbps = 60_000)

        settings.write(quality)

        assertEquals(quality, settings.read())
        val text = file.readText()
        assertTrue("uniqueid=abc" in text)
        assertTrue("1\\apps\\1\\name=Blue Prince" in text)
        assertEquals(1, Regex("^bitrate=", RegexOption.MULTILINE).findAll(text.substringBefore("[hosts]")).count())
    }

    @Test
    fun `pairing in the settings file is readable by the GameStream library`() {
        val file = File.createTempFile("Moonlight", ".conf").apply {
            writeText(
                "[General]\n" +
                    "certificate=\"@ByteArray(-----BEGIN CERTIFICATE-----\\nAAA\\n-----END CERTIFICATE-----\\n)\"\n" +
                    "key=@ByteArray(-----BEGIN PRIVATE KEY-----\\nCCC\\n-----END PRIVATE KEY-----\\n)\n" +
                    "[hosts]\n1\\localaddress=192.168.7.70\n1\\localport=47989\n1\\manualaddress=\n" +
                    "1\\srvcert=@ByteArray(-----BEGIN CERTIFICATE-----\\nBBB\\n-----END CERTIFICATE-----\\n)\n",
            )
            deleteOnExit()
        }

        val config = assertNotNull(MoonlightQtConfig.read(MoonlightSettings(file).file.toPath()))

        assertEquals("-----BEGIN CERTIFICATE-----\nAAA\n-----END CERTIFICATE-----\n", config.clientCertificatePem)
        assertEquals("-----BEGIN PRIVATE KEY-----\nCCC\n-----END PRIVATE KEY-----\n", config.clientKeyPem)
        assertEquals("-----BEGIN CERTIFICATE-----\nBBB\n-----END CERTIFICATE-----\n", config.serverCertificatePem)
        assertEquals("192.168.7.70", config.address)
        assertEquals(47984, config.httpsPort)
    }
}
