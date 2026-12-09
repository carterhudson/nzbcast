package slothstream.tv.moonlight

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MoonlightCliTest {
    @Test
    fun readsVisibleAppsWithBoxArt() {
        val csv = """
            Name, ID, HDR Support, App Collection Game, Hidden, Direct Launch, Boxart URL
            "Slay the Spire 2",362335292,true,false,false,false,"file:///home/kiosk/Moonlight Game Streaming Project/362335292.png"
            "Deep Rock Galactic: Survivor, Deluxe",390062931,true,false,false,false,""
            "Remote Input",2147483506,true,false,true,false,"file:///home/kiosk/art/2147483506.png"
        """.trimIndent()

        val apps = parseApps(host = "PC", csv = csv)

        assertEquals(
            listOf(
                GameApp(host = "PC", id = 362335292, name = "Slay the Spire 2", boxArt = File("/home/kiosk/Moonlight Game Streaming Project/362335292.png")),
                GameApp(host = "PC", id = 390062931, name = "Deep Rock Galactic: Survivor, Deluxe", boxArt = null),
            ),
            apps,
        )
    }

    @Test
    fun unreachablePcHasNoApps() {
        assertNull(parseApps(host = "PC", csv = "Failed to connect to PC\n"))
    }

    @Test
    fun readsPairedHostName() {
        val file = File.createTempFile("Moonlight", ".conf").apply {
            writeText("[General]\nfps=60\n[hosts]\n1\\apps\\1\\name=DREDGE\n1\\hostname=DESKTOP-5U83FLN\n")
            deleteOnExit()
        }

        assertEquals("DESKTOP-5U83FLN", MoonlightSettings(file).hostName())
    }
}
