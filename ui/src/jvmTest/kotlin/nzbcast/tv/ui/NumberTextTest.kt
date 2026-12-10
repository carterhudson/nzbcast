package nzbcast.tv.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class NumberTextTest {
    @Test
    fun `shows every decimal place`() {
        assertEquals("2.0", 2.0.toFixed(1))
        assertEquals("2.5", 2.46.toFixed(1))
        assertEquals("0.001", 0.0005.toFixed(3))
        assertEquals("-1.25", (-1.25).toFixed(2))
        assertEquals("3", 2.6.toFixed(0))
    }

    @Test
    fun `pads episode codes`() {
        assertEquals("S01E08", episodeCode(season = 1, episode = 8))
        assertEquals("S12E103", episodeCode(season = 12, episode = 103))
    }
}
