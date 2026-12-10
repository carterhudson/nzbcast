package nzbcast.tv.moonlight

import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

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

    @Test
    fun aCommandThatAnswersGivesItsOutput() {
        assertEquals(
            expected = "apps\n",
            actual = runWithTimeout(
                command = listOf("echo", "apps"),
                timeout = 5.seconds,
            ),
        )
        assertNull(
            runWithTimeout(
                command = listOf("false"),
                timeout = 5.seconds,
            ),
        )
    }

    @Test
    fun aHungCommandIsKilledWithItsChildren() {
        val childPidFile = File.createTempFile("child", ".pid").apply { deleteOnExit() }
        val output = runWithTimeout(
            command = listOf("sh", "-c", "sleep 30 & echo $! > ${childPidFile.path}; wait"),
            timeout = 500.milliseconds,
        )
        assertNull(output)
        val child = ProcessHandle.of(childPidFile.readText().trim().toLong())
        // Killed children exit at once; a surviving one would still be sleeping after a second.
        child.ifPresent { runCatching { it.onExit().get(1, TimeUnit.SECONDS) } }
        assertFalse(child.map { it.isAlive }.orElse(false))
    }
}
