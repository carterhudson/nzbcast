package slothstream.tv.player

/** Where mpv was in the current file, as last asked. */
data class PlaybackPosition(
    val positionSeconds: Double,
    val durationSeconds: Double,
)
