package slothstream.tv.moonlight

import kotlin.math.roundToInt

/** Picture heights to step through, and the most bitrate each is worth (Kbps, HEVC at 60 fps). */
private val LADDER = listOf(
    720 to 15_000,
    1080 to 30_000,
    1440 to 50_000,
    2160 to 80_000,
)

private const val MIN_BITRATE_KBPS = 5_000

/** Above this share of frames lost to the network, the bitrate comes down. */
private const val LOSSY_PERCENT = 2.0

/** Below this, the session was clean and quality may go up. */
private const val CLEAN_PERCENT = 0.5

/** The quality to start from on a [screenHeight] TV: its own resolution at 60 fps, three quarters of the cap. */
fun startingQuality(screenHeight: Int): StreamQuality {
    val (height, cap) = LADDER.lastOrNull { it.first <= screenHeight } ?: LADDER.first()
    return quality(height = height, fps = 60, bitrateKbps = cap * 3 / 4)
}

/**
 * The next session's quality after one with [stats]. Losses on the network lower the bitrate; a decoder that cannot
 * keep up lowers the resolution; a clean session raises the bitrate toward the resolution's cap, then the
 * resolution, up to the screen's own.
 */
fun tune(
    current: StreamQuality,
    stats: SessionStats,
    screenHeight: Int,
): StreamQuality {
    val frameMillis = 1000.0 / current.fps
    val step = LADDER.indexOfLast { it.first <= current.height }.coerceAtLeast(0)
    val cap = LADDER[step].second

    // Decoding at most of a frame's time leaves no room: the picture falls behind or drops.
    if (stats.averageDecodeMillis > frameMillis * 0.8) {
        if (step == 0) return current.copy(fps = 30)
        val (height, lowerCap) = LADDER[step - 1]
        return quality(height = height, fps = current.fps, bitrateKbps = minOf(current.bitrateKbps, lowerCap))
    }
    if (stats.lossPercent > LOSSY_PERCENT) {
        return current.copy(bitrateKbps = (current.bitrateKbps * 0.75).roundToInt().coerceAtLeast(MIN_BITRATE_KBPS))
    }
    if (stats.lossPercent >= CLEAN_PERCENT) return current

    if (current.bitrateKbps < cap) {
        return current.copy(bitrateKbps = minOf(cap, (current.bitrateKbps * 1.1).roundToInt()))
    }
    val next = LADDER.getOrNull(step + 1)
    // A step up only with decoding time to spare, as the next size takes over twice the work.
    if (next == null || next.first > screenHeight || stats.averageDecodeMillis > frameMillis * 0.4) return current
    return quality(height = next.first, fps = current.fps, bitrateKbps = next.second * 3 / 4)
}

private fun quality(height: Int, fps: Int, bitrateKbps: Int) = StreamQuality(
    width = height * 16 / 9,
    height = height,
    fps = fps,
    bitrateKbps = bitrateKbps,
)
