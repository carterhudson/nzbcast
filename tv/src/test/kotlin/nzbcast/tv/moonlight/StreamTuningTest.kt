package nzbcast.tv.moonlight

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StreamTuningTest {
    private val fourK = StreamQuality(width = 3840, height = 2160, fps = 60, bitrateKbps = 60_000)

    private fun stats(loss: Double = 0.0, decode: Double = 4.0) = SessionStats(
        networkDropPercent = loss,
        jitterDropPercent = 0.0,
        averageDecodeMillis = decode,
    )

    @Test
    fun `starts at the screen's resolution`() {
        assertEquals(fourK, startingQuality(screenHeight = 2160))
        assertEquals(1080, startingQuality(screenHeight = 1080).height)
    }

    @Test
    fun `network loss lowers bitrate`() {
        assertEquals(45_000, tune(fourK, stats(loss = 5.0), screenHeight = 2160).bitrateKbps)
    }

    @Test
    fun `slow decoding steps resolution down`() {
        val next = tune(fourK, stats(decode = 15.0), screenHeight = 2160)
        assertEquals(StreamQuality(width = 2560, height = 1440, fps = 60, bitrateKbps = 50_000), next)
    }

    @Test
    fun `clean session raises bitrate then resolution`() {
        assertEquals(66_000, tune(fourK, stats(), screenHeight = 2160).bitrateKbps)
        val atCap = StreamQuality(width = 1920, height = 1080, fps = 60, bitrateKbps = 30_000)
        assertEquals(1440, tune(atCap, stats(), screenHeight = 2160).height)
        // Never past the screen's own resolution.
        assertEquals(atCap, tune(atCap, stats(), screenHeight = 1080))
    }

    @Test
    fun `reads the last session from the log`() {
        val log = """
            Global video stats
            Incoming frame rate from network: 59.94 FPS
            Frames dropped by your network connection: 16.44%
            Frames dropped due to network jitter: 14.11%
            Average decoding time: 3.20 ms
        """.trimIndent()
        assertEquals(SessionStats(16.44, 14.11, 3.2), parseSessionStats(log))
        assertNull(parseSessionStats("Qt Info: no stream started"))
    }
}
