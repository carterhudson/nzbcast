package nzbcast.tv.detail

import nzbcast.tv.ui.episodeCode
import nzbcast.tv.player.PlayerLanguages
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nzbcast.shared.PlayFailure
import nzbcast.shared.PlayResult
import nzbcast.shared.PlayTarget
import nzbcast.shared.ProgressReport
import nzbcast.shared.ResumePoint
import nzbcast.shared.TitleDetail
import nzbcast.shared.TitleSummary
import nzbcast.tv.data.ServerApi
import nzbcast.tv.player.PlaybackPosition
import nzbcast.tv.player.StartPosition

/**
 * The detail page's playback: finds a release for a target, asks the screen to start mpv, and saves progress while
 * it plays. Shares the page's [state], where it sets the play status.
 */
class DetailPlayback(
    private val title: TitleSummary,
    private val api: ServerApi,
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<DetailUiState>,
    /** Reloads resume point and watched marks once playback has ended and its last position is saved. */
    private val onProgressSaved: suspend () -> Unit,
) {
    private val effectChannel = Channel<DetailEffect>(Channel.BUFFERED)
    val effects: Flow<DetailEffect> = effectChannel.receiveAsFlow()

    /** Plays [target]; with a [resume] point, asks for its release first and starts where it stopped. */
    fun play(
        target: PlayTarget,
        label: String,
        resume: ResumePoint?,
        sourceId: String? = null,
        failedSourceId: String? = null,
    ) {
        val loaded = state.value as? DetailUiState.Loaded ?: return
        if (loaded.playStatus is PlayStatus.Finding) return
        // Pressing an unavailable title searches again; if still nothing plays, the release chooser opens.
        val wasUnavailable = loaded.isUnavailable(target)

        setPlayStatus(PlayStatus.Finding(target))
        scope.launch {
            when (val result = findRelease(target, resume, sourceId, failedSourceId)) {
                is PlayResult.Started -> {
                    setPlayStatus(PlayStatus.Idle)
                    markUnavailable(
                        target = target,
                        unavailable = false,
                    )
                    effectChannel.send(
                        DetailEffect.StartPlayer(
                            streamUrl = result.streamUrl,
                            title = label,
                            target = target,
                            sourceId = result.source.id,
                            start = resume?.let { resumeStart(it, playedSourceId = result.source.id) }
                                ?: StartPosition.AtSeconds(0.0),
                            anime = loaded.detail.anime,
                            languages = PlayerLanguages(
                                audioCodes = result.languageCodes,
                                subtitleCodes = result.subtitleCodes,
                                subtitlesAlways = result.subtitlesAlways,
                            ),
                            hasNextEpisode = target is PlayTarget.Episode && loaded.detail.hasEpisodeAfter(target),
                        ),
                    )
                }
                is PlayResult.Failed -> {
                    setPlayStatus(
                        PlayStatus.Failed(
                            target = target,
                            why = result.why,
                        ),
                    )
                    if (result.why.isUnavailable()) {
                        markUnavailable(
                            target = target,
                            unavailable = true,
                        )
                    }
                    if (wasUnavailable && sourceId == null && result.why.opensChooser()) {
                        effectChannel.send(
                            DetailEffect.OpenSources(
                                target = target,
                                label = label,
                                note = result.why.chooserNote(),
                            ),
                        )
                    }
                }
            }
        }
    }

    /** Saves the position during playback; the page refreshes when playback ends. */
    fun onPlaybackProgress(
        target: PlayTarget,
        sourceId: String,
        position: PlaybackPosition,
    ) {
        scope.launch {
            reportProgress(
                target = target,
                sourceId = sourceId,
                position = position,
            )
        }
    }

    /** Saves where playback stopped, refreshes the page, then calls [afterRefresh]. */
    fun onPlaybackEnded(
        target: PlayTarget,
        sourceId: String,
        position: PlaybackPosition,
        afterRefresh: suspend () -> Unit = {},
    ) {
        scope.launch {
            val reported = reportProgress(
                target = target,
                sourceId = sourceId,
                position = position,
            )

            if (!reported) return@launch
            onProgressSaved()
            afterRefresh()
        }
    }

    private suspend fun findRelease(
        target: PlayTarget,
        resume: ResumePoint?,
        sourceId: String?,
        failedSourceId: String?,
    ): PlayResult = try {
        api.play(
            target = target,
            // A stalled release is the resume point's own; it must not be preferred again.
            preferredSourceId = resume?.sourceId?.takeIf { it != failedSourceId },
            sourceId = sourceId,
            failedSourceId = failedSourceId,
        )
    } catch (exception: CancellationException) {
        throw exception
    } catch (_: Exception) {
        PlayResult.Failed(PlayFailure.Unreachable("The NzbCast server"))
    }

    // ponytail: a lost progress report is not retried; the next one, seconds later, replaces it.
    private suspend fun reportProgress(
        target: PlayTarget,
        sourceId: String,
        position: PlaybackPosition,
    ): Boolean = try {
        api.reportProgress(
            ProgressReport(
                title = title,
                target = target,
                positionSeconds = position.positionSeconds,
                durationSeconds = position.durationSeconds,
                sourceId = sourceId,
            ),
        )
        true
    } catch (exception: CancellationException) {
        throw exception
    } catch (_: Exception) {
        false
    }

    private fun setPlayStatus(status: PlayStatus) = state.update { current ->
        (current as? DetailUiState.Loaded)?.copy(playStatus = status) ?: current
    }

    /** Shows the server's new mark on the page at once. */
    private fun markUnavailable(
        target: PlayTarget,
        unavailable: Boolean,
    ) = state.update { current ->
        (current as? DetailUiState.Loaded)?.withUnavailable(
            target = target,
            unavailable = unavailable,
        ) ?: current
    }
}

/** "Frieren" for a movie, "Frieren · S01E08" for an episode. */
internal fun playerLabel(
    detail: TitleDetail,
    target: PlayTarget,
): String = when (target) {
    is PlayTarget.Movie -> detail.summary.name
    is PlayTarget.Episode -> "${detail.summary.name} · ${episodeCode(season = target.season, episode = target.episode)}"
}
