package nzbcast.server.logs

import java.time.LocalTime
import kotlin.io.path.createTempDirectory
import kotlin.io.path.exists
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LogBufferTest {
    private val noon = { LocalTime.NOON }

    @Test
    fun `lines after a seq come back in order and the oldest fall out`() {
        val logs = LogBuffer(
            file = createTempDirectory().resolve("server.log"),
            capacity = 3,
            clock = noon,
        )
        listOf("one", "two", "three", "four").forEach(logs::add)
        assertEquals(listOf("two", "three", "four"), logs.after(-1).map { it.text })
        assertEquals(listOf("four"), logs.after(2).map { it.text })
        assertEquals("12:00:00", logs.after(2).single().time)
    }

    @Test
    fun `a restart reads the lines back and a seq from before it gets them all`() {
        val file = createTempDirectory().resolve("server.log")
        val before = LogBuffer(file = file, clock = noon)
        repeat(5) { before.add("line $it") }
        val after = LogBuffer(file = file, clock = noon)
        after.add("started")
        assertEquals(
            expected = (0..4).map { "line $it" } + "started",
            actual = after.after(-1).map { it.text },
        )
        assertEquals(6, after.after(99).size)
    }

    @Test
    fun `a full file rolls over and both files are read back`() {
        val file = createTempDirectory().resolve("server.log")
        val logs = LogBuffer(file = file, maxFileBytes = 30, clock = noon)
        repeat(4) { logs.add("line $it") }
        assertTrue(file.resolveSibling("server.log.1").exists())
        assertEquals((0..3).map { "line $it" }, LogBuffer(file = file, clock = noon).after(-1).map { it.text })
    }

    @Test
    fun `keys and passwords are hidden`() {
        val logs = LogBuffer(file = createTempDirectory().resolve("server.log"), clock = noon)
        logs.add("GET https://indexer.example/api?t=search&apikey=abc123&q=x password=hunter2")
        assertEquals(
            expected = "GET https://indexer.example/api?t=search&apikey=***&q=x password=***",
            actual = logs.after(-1).single().text,
        )
    }

    @Test
    fun `clearing forgets every line, also after a restart, and numbering goes on`() {
        val file = createTempDirectory().resolve("server.log")
        val logs = LogBuffer(file = file, clock = noon)
        repeat(3) { logs.add("old $it") }
        logs.clear()
        logs.add("new")
        assertEquals(listOf("new"), logs.after(2).map { it.text })
        assertEquals(listOf("new"), LogBuffer(file = file, clock = noon).after(-1).map { it.text })
    }
}
