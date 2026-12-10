package nzbcast.tv.settings

import nzbcast.shared.LogLine
import kotlin.test.Test
import kotlin.test.assertEquals

class FollowedByTest {
    private fun lines(vararg seqs: Long) = seqs.map { LogLine(seq = it, time = "12:00:00", text = "line $it") }

    @Test
    fun `newer lines go after the ones shown`() {
        assertEquals(lines(0, 1, 2, 3), lines(0, 1).followedBy(lines(2, 3)))
    }

    @Test
    fun `lines numbered from zero again after a restart replace the ones shown`() {
        assertEquals(lines(0, 1), lines(5, 6, 7).followedBy(lines(0, 1)))
    }

    @Test
    fun `nothing new keeps the lines shown`() {
        assertEquals(lines(0, 1), lines(0, 1).followedBy(emptyList()))
    }
}
