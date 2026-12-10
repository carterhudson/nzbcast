package nzbcast.web

import kotlinx.coroutines.suspendCancellableCoroutine
import nzbcast.tv.data.ServerApi
import nzbcast.tv.input.PadButton
import nzbcast.tv.player.PlaybackEnd
import nzbcast.tv.player.PlaybackPosition
import nzbcast.tv.player.PlayerLanguages
import nzbcast.tv.player.StartPosition
import nzbcast.tv.player.TrackChoice
import nzbcast.tv.player.VideoPlayer
import kotlin.coroutines.resume

/**
 * Plays in the page through the server's /play, which hands the browser the release as it is or converted to what
 * the browser decodes. The server picks the audio track by its language settings, so saved tracks do not apply here.
 */
class BrowserVideoPlayer(
    private val api: ServerApi,
) : VideoPlayer {
    private var overlay: PlayerOverlay? = null

    /** While a video is open it takes every press, as mpv does on the TV; true when it took [button]. */
    fun handle(button: PadButton): Boolean {
        val overlay = overlay ?: return false
        overlay.onPress(button)
        return true
    }

    override suspend fun play(
        streamUrl: String,
        title: String,
        start: StartPosition,
        anime: Boolean,
        languages: PlayerLanguages,
        savedTracks: TrackChoice?,
        hasNextEpisode: Boolean,
        onProgress: (PlaybackPosition) -> Unit,
        onTracks: (TrackChoice) -> Unit,
    ): PlaybackEnd {
        val streamId = streamUrl.substringAfterLast('/')
        val videoCodecs = supportedCodecs("video")
        val audioCodecs = supportedCodecs("audio")
        val info = api.playInfo(
            streamId = streamId,
            videoCodecs = videoCodecs,
            audioCodecs = audioCodecs,
        )
        val startSeconds = when (start) {
            is StartPosition.AtSeconds -> start.seconds
            is StartPosition.AtFraction -> start.fraction * info.durationSeconds
        }
        return suspendCancellableCoroutine { continuation ->
            val opened = PlayerOverlay(
                streamId = streamId,
                codecQuery = "video=$videoCodecs&audio=$audioCodecs",
                info = info,
                title = title,
                startSeconds = startSeconds,
                onProgress = onProgress,
                onClosed = { end ->
                    overlay = null
                    if (continuation.isActive) continuation.resume(end)
                },
            )
            overlay = opened
            continuation.invokeOnCancellation { opened.close() }
        }
    }
}

/**
 * The codecs this browser decodes in an MP4, by the names ffprobe gives them, comma separated. [kind] is video or
 * audio. Each is checked with one representative codec string.
 */
private fun supportedCodecs(kind: String): String = js(
    """(() => {
    const probes = {
        video: { h264: 'video/mp4; codecs="avc1.640028"', hevc: 'video/mp4; codecs="hvc1.1.6.L120.90"',
            av1: 'video/mp4; codecs="av01.0.08M.08"', vp9: 'video/mp4; codecs="vp09.00.40.08"' },
        audio: { aac: 'audio/mp4; codecs="mp4a.40.2"', opus: 'audio/mp4; codecs="opus"',
            mp3: 'audio/mp4; codecs="mp4a.6B"', flac: 'audio/mp4; codecs="flac"', ac3: 'audio/mp4; codecs="ac-3"',
            eac3: 'audio/mp4; codecs="ec-3"' },
    };
    return Object.keys(probes[kind])
        .filter(name => window.MediaSource && MediaSource.isTypeSupported(probes[kind][name]))
        .join(',');
    })()""",
)
