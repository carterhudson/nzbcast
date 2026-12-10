package nzbcast.server.browser

import kotlinx.serialization.Serializable

/** What a browser player needs before it plays: how long the release is, and how to seek in it. */
@Serializable
data class PlayInfo(
    val durationSeconds: Double,
    /** True when the stream comes from ffmpeg: it has no seekable length, so seeking asks again with ?start=. */
    val seeksByRestart: Boolean,
)
