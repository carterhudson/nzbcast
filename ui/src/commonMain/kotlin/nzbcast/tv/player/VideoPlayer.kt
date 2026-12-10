package nzbcast.tv.player

/** Plays a stream full screen until the viewer stops: mpv on the TV, a video element in the browser. */
interface VideoPlayer {
    /**
     * Plays [streamUrl] from [start] and returns how it ended: where it stopped, and whether the stream stalled.
     * Each position along the way goes to [onProgress], so a crash or power cut loses only seconds; the tracks the
     * viewer settles on go to [onTracks].
     */
    suspend fun play(
        streamUrl: String,
        title: String,
        start: StartPosition,
        anime: Boolean,
        languages: PlayerLanguages,
        savedTracks: TrackChoice?,
        hasNextEpisode: Boolean,
        onProgress: (PlaybackPosition) -> Unit,
        onTracks: (TrackChoice) -> Unit,
    ): PlaybackEnd
}
