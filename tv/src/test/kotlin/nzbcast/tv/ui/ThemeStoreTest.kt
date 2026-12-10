package nzbcast.tv.ui

import nzbcast.tv.data.PropertiesFileStore
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class ThemeStoreTest {
    @Test
    fun `keeps the chosen theme across restarts`() {
        val file = File.createTempFile("theme", ".properties").apply { delete(); deleteOnExit() }

        assertEquals(Palette.Canopy, ThemeStore(PropertiesFileStore(file)).palette.value)
        ThemeStore(PropertiesFileStore(file)).select(Palette.Tide)

        assertEquals(Palette.Tide, ThemeStore(PropertiesFileStore(file)).palette.value)
    }

    @Test
    fun `unknown theme falls back to Canopy`() {
        val file = File.createTempFile("theme", ".properties").apply { writeText("theme=Neon\n"); deleteOnExit() }

        assertEquals(Palette.Canopy, ThemeStore(PropertiesFileStore(file)).palette.value)
    }

    @Test
    fun `colours go to mpv as RGB hex`() {
        assertEquals("E0B45E", Palette.Canopy.accent.rgbHex())
    }
}
