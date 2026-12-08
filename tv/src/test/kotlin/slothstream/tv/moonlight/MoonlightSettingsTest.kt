package slothstream.tv.moonlight

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MoonlightSettingsTest {
    @Test
    fun writesQualityUnderGeneralAndKeepsEverythingElse() {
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
}
