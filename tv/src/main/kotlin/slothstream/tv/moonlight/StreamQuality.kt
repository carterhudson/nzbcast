package slothstream.tv.moonlight

/** What Moonlight asks the PC to stream: picture size, frame rate and bitrate. */
data class StreamQuality(
    val width: Int,
    val height: Int,
    val fps: Int,
    val bitrateKbps: Int,
)
