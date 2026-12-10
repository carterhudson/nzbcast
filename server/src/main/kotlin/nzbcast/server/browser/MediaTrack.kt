package nzbcast.server.browser

/** One stream inside a release, as ffprobe numbers it. */
data class MediaTrack(
    val index: Int,
    val codec: String,
    val language: String? = null,
    /** Ten or more bits per sample: browsers decode no such H.264. */
    val highBitDepth: Boolean = false,
)
