package slothstream.tv.moonlight

/**
 * The figures Moonlight logs when a stream ends. Drops are percentages of frames; decoding time is per frame.
 * Missing figures read as zero, so a log from another version tunes cautiously rather than wildly.
 */
data class SessionStats(
    val networkDropPercent: Double,
    val jitterDropPercent: Double,
    val averageDecodeMillis: Double,
) {
    val lossPercent get() = networkDropPercent + jitterDropPercent
}

private val NETWORK_DROPS = Regex("""Frames dropped by your network connection: ([\d.]+)%""")
private val JITTER_DROPS = Regex("""Frames dropped due to network jitter: ([\d.]+)%""")
private val DECODE_TIME = Regex("""Average decoding time: ([\d.]+) ms""")

/** The last session's figures in a Moonlight log; null when no stream ran (only the app list was used). */
fun parseSessionStats(log: String): SessionStats? {
    fun last(pattern: Regex) = pattern.findAll(log).lastOrNull()?.groupValues?.get(1)?.toDoubleOrNull()

    val network = last(NETWORK_DROPS) ?: return null
    return SessionStats(
        networkDropPercent = network,
        jitterDropPercent = last(JITTER_DROPS) ?: 0.0,
        averageDecodeMillis = last(DECODE_TIME) ?: 0.0,
    )
}
