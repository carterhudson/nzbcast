package slothstream.server.playback

import kotlinx.coroutines.delay
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import slothstream.server.Outcome
import kotlin.test.Test
import kotlin.test.assertEquals

class FirstSuccessTest {
    @Test
    fun deadReleasesAreTriedThreeAtATimeAndTheFirstReadyWins() = runTest {
        // a, b, c, d and g die after 5 s; e is ready after 10 s; f would be ready later but is cancelled.
        val readyAfter = mapOf("e" to 10_000L, "f" to 20_000L)
        val started = mutableListOf<String>()
        val failed = mutableListOf<String>()
        val winner = firstSuccess(
            candidates = listOf("a", "b", "c", "d", "e", "f", "g"),
            parallelism = 3,
            keepStarting = { true },
            onStarted = { started += it },
            onUnavailable = { candidate, _ -> failed += candidate },
            attempt = { candidate ->
                val ready = readyAfter[candidate]
                delay(ready ?: 5_000)
                if (ready != null) Outcome.Ok("stream-$candidate") else Outcome.Unavailable("NzbDAV", "dead")
            },
        )
        assertEquals("e" to "stream-e", winner)
        assertEquals(listOf("a", "b", "c", "d", "e", "f", "g"), started)
        assertEquals(listOf("a", "b", "c", "d"), failed)
        assertEquals(15_000, currentTime) // a, b, c died at 5 s and d, e, f took their places; d died at 10 s and g started; e was ready at 15 s
    }
}
