package nzbcast.server.catalog

import nzbcast.shared.PlayTarget
import nzbcast.shared.ResumePoint
import nzbcast.shared.WatchProgress
import kotlin.test.Test
import kotlin.test.assertEquals

class WatchProgressMappingTest {
    @Test
    fun `episode part way through`() {
        val resume = ResumePoint(
            target = PlayTarget.Episode(tmdbId = 1, season = 1, episode = 2),
            positionSeconds = 1080.0,
            durationSeconds = 2940.0,
        )

        assertEquals(
            WatchProgress(episode = "S1 E2", fraction = 1080f / 2940f, minutesLeft = 31),
            resume.toWatchProgress(),
        )
    }

    @Test
    fun `next episode not started has no time left`() {
        val resume = ResumePoint(
            target = PlayTarget.Episode(tmdbId = 1, season = 2, episode = 1),
            positionSeconds = 0.0,
        )

        assertEquals(WatchProgress(episode = "S2 E1", fraction = 0f, minutesLeft = null), resume.toWatchProgress())
    }

    @Test
    fun `movie has no episode label`() {
        val resume = ResumePoint(
            target = PlayTarget.Movie(tmdbId = 7),
            positionSeconds = 600.0,
            durationSeconds = 6000.0,
        )

        assertEquals(WatchProgress(episode = null, fraction = 0.1f, minutesLeft = 90), resume.toWatchProgress())
    }
}
