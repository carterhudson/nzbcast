package slothstream.tv.player

/**
 * How a play ended: where it stopped ([position] is null if mpv never reported one), and whether the stream had
 * stopped delivering, so the app quit mpv itself rather than the viewer quitting or the video ending.
 */
data class PlaybackEnd(
    val position: PlaybackPosition?,
    val stalled: Boolean,
)
