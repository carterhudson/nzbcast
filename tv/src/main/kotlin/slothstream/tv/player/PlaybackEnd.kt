package slothstream.tv.player

/**
 * How a play ended: where it stopped ([position] is null if mpv never reported one), whether the stream had
 * stopped delivering, so the app quit mpv itself, and whether the viewer chose Next episode in the controls.
 */
data class PlaybackEnd(
    val position: PlaybackPosition?,
    val stalled: Boolean,
    val nextRequested: Boolean,
)
