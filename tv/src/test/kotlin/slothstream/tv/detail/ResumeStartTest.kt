package slothstream.tv.detail

import slothstream.shared.PlayTarget
import slothstream.shared.ResumePoint
import slothstream.tv.player.StartPosition
import kotlin.test.Test
import kotlin.test.assertEquals

class ResumeStartTest {
    private val resume = ResumePoint(
        target = PlayTarget.Movie(1),
        positionSeconds = 1_210.0,
        durationSeconds = 2_400.0,
        sourceId = "release-a",
    )

    @Test
    fun sameReleaseResumesAtTheSavedTimeLessTheRewind() {
        assertEquals(
            expected = StartPosition.AtSeconds(1_200.0),
            actual = resumeStart(resume, playedSourceId = "release-a"),
        )
    }

    @Test
    fun otherReleaseResumesAtTheSavedFraction() {
        assertEquals(
            expected = StartPosition.AtFraction(0.5),
            actual = resumeStart(resume, playedSourceId = "release-b"),
        )
        assertEquals(
            expected = "50.000%",
            actual = StartPosition.AtFraction(0.5).mpvArgument(),
        )
    }

    @Test
    fun nextEpisodeStartsFromTheBeginning() {
        assertEquals(
            expected = StartPosition.AtSeconds(0.0),
            actual = resumeStart(resume.copy(positionSeconds = 0.0, sourceId = null), playedSourceId = "release-b"),
        )
    }
}
