package nzbcast.server.remote

import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class RemoteQueriesTest {
    @Test
    fun `waits for the next query and times out without one`() = runBlocking {
        val queries = RemoteQueries()
        val start = assertNotNull(queries.next(after = 0, wait = 1.seconds))

        assertNull(queries.next(after = start.number, wait = 50.milliseconds))

        val waiting = async { queries.next(after = start.number, wait = 5.seconds) }
        delay(50.milliseconds)
        queries.post("dune")
        assertEquals("dune", waiting.await()?.text)
    }
}
