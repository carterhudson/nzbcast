package slothstream.tv.detail

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds
import slothstream.shared.EpisodeSummary
import slothstream.shared.MediaType
import slothstream.shared.PlayTarget
import slothstream.shared.ResumePoint
import slothstream.shared.TitleSummary
import slothstream.shared.TitleDetail
import slothstream.tv.player.PlaybackPosition
import slothstream.tv.data.ServerApi

/** The share of an episode that counts as watched to the end, matching the server's. */
private const val UP_NEXT_FRACTION = 0.9

private val SEARCH_AHEAD_DELAY = 1.seconds

class DetailViewModel(
    private val title: TitleSummary,
    private val api: ServerApi,
    private val scope: CoroutineScope,
    /** Details the previous screen already has, shown at once (so the page can animate in) while a fresh copy loads. */
    preloaded: TitleDetail? = null,
) {
    private val mutableState = MutableStateFlow<DetailUiState>(DetailUiState.Loading(title))
    val state: StateFlow<DetailUiState> = mutableState.asStateFlow()

    private val playback = DetailPlayback(
        title = title,
        api = api,
        scope = scope,
        state = mutableState,
        onProgressSaved = ::refreshProgress,
    )

    private val watchedMarks = DetailWatchedMarks(
        title = title,
        api = api,
        scope = scope,
        state = mutableState,
        onMarksSaved = ::refreshProgress,
    )

    /** Starting mpv, for the screen to carry out. */
    val effects: Flow<DetailEffect> = playback.effects

    init {
        load(preloaded)
    }

    fun onRetryClicked() = load()

    private var episodesJob: Job? = null

    /** Movies only, from the start; shows play from their episode cards. */
    fun onPlayClicked() {
        val detail = (mutableState.value as? DetailUiState.Loaded)?.detail ?: return
        play(
            target = PlayTarget.Movie(detail.summary.tmdbId),
            label = detail.summary.name,
            resume = null,
        )
    }

    fun onContinueClicked() {
        val detail = (mutableState.value as? DetailUiState.Loaded)?.detail ?: return
        val resume = detail.resume ?: return
        play(
            target = resume.target,
            label = playerLabel(detail, resume.target),
            resume = resume,
        )
    }

    /** The episode card with focus, so a held Cross knows what to mark. Null when focus is elsewhere. */
    private var focusedEpisode: EpisodeSummary? = null

    fun onEpisodeFocusChanged(
        episode: EpisodeSummary,
        focused: Boolean,
    ) {
        if (focused) focusedEpisode = episode else if (focusedEpisode == episode) focusedEpisode = null
        if (focused) {
            searchAhead(
                PlayTarget.Episode(
                    tmdbId = title.tmdbId,
                    season = episode.season,
                    episode = episode.number,
                ),
            )
        }
    }

    private var searchAheadJob: Job? = null

    /**
     * Asks the server for [target]'s releases once focus has rested on it for a second. The server keeps them for
     * ten minutes, so pressing Play then skips the indexer search, about two seconds.
     */
    private fun searchAhead(target: PlayTarget) {
        searchAheadJob?.cancel()
        searchAheadJob = scope.launch {
            delay(SEARCH_AHEAD_DELAY)
            try {
                api.sources(target)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                // Only a head start; Play searches again.
            }
        }
    }

    /** The season tab with focus, so a held Cross can mark a whole season. */
    private var focusedSeason: Int? = null

    fun onSeasonFocusChanged(
        season: Int,
        focused: Boolean,
    ) {
        if (focused) focusedSeason = season else if (focusedSeason == season) focusedSeason = null
    }

    /** A held Cross toggles watched on what has focus: an episode card, a season tab, or the whole title. */
    fun onToggleWatchedPressed() = watchedMarks.toggle(
        focusedEpisode = focusedEpisode,
        focusedSeason = focusedSeason,
    )

    /** Reloads what progress changes: resume point, watched flags and counts, and the visible season's episodes. */
    private suspend fun refreshProgress() {
        val fresh = api.detail(title)
        updateDetail { it.copy(resume = fresh.resume, watched = fresh.watched, seasons = fresh.seasons) }
        val season = (mutableState.value as? DetailUiState.Loaded)?.selectedSeason ?: return
        val episodes = api.episodes(
            showId = title.tmdbId,
            season = season,
        )
        mutableState.update { current ->
            (current as? DetailUiState.Loaded)
                ?.takeIf { it.selectedSeason == season }
                ?.copy(episodes = EpisodesState.Loaded(episodes))
                ?: current
        }
    }

    fun onPlaybackProgress(
        target: PlayTarget,
        sourceId: String,
        position: PlaybackPosition,
    ) = playback.onPlaybackProgress(
        target = target,
        sourceId = sourceId,
        position = position,
    )

    fun onPlaybackEnded(
        target: PlayTarget,
        sourceId: String,
        position: PlaybackPosition,
    ) = playback.onPlaybackEnded(
        target = target,
        sourceId = sourceId,
        position = position,
        afterRefresh = {
            offerUpNext(
                ended = target,
                position = position,
            )
        },
    )

    /**
     * Next episode in the player's controls: counts this episode as watched, then plays the one after it once the
     * server's resume point has moved on.
     */
    fun onNextEpisodeRequested(
        target: PlayTarget,
        sourceId: String,
        position: PlaybackPosition,
    ) {
        val finished = position.copy(positionSeconds = position.durationSeconds)
        playback.onPlaybackEnded(
            target = target,
            sourceId = sourceId,
            position = finished,
            afterRefresh = {
                offerUpNext(
                    ended = target,
                    position = finished,
                )
                onUpNextPlayClicked()
            },
        )
    }

    /**
     * The release stopped delivering mid-play: saves the position, then plays another release from there. The server
     * marks the stalled one failed, so it is not picked again.
     */
    fun onPlaybackStalled(
        target: PlayTarget,
        sourceId: String,
        label: String,
        position: PlaybackPosition,
    ) {
        onPlaybackProgress(
            target = target,
            sourceId = sourceId,
            position = position,
        )
        play(
            target = target,
            label = label,
            resume = ResumePoint(
                target = target,
                positionSeconds = position.positionSeconds,
                durationSeconds = position.durationSeconds,
                sourceId = sourceId,
            ),
            failedSourceId = sourceId,
        )
    }

    fun onUpNextPlayClicked() {
        if ((mutableState.value as? DetailUiState.Loaded)?.upNext == null) return
        onContinueClicked()
    }

    fun onUpNextCancelClicked() = setUpNext(null)

    /**
     * Offers the next episode once [ended] was watched to the end. The refreshed resume point already names it: the
     * server moves Continue to the next episode when one finishes.
     */
    private fun offerUpNext(
        ended: PlayTarget,
        position: PlaybackPosition,
    ) {
        if (ended !is PlayTarget.Episode) return
        if (position.durationSeconds <= 0) return
        if (position.positionSeconds < UP_NEXT_FRACTION * position.durationSeconds) return
        val loaded = mutableState.value as? DetailUiState.Loaded ?: return
        val next = loaded.detail.resume?.target as? PlayTarget.Episode ?: return
        if (next == ended) return

        val name = (loaded.episodes as? EpisodesState.Loaded)
            ?.episodes
            ?.firstOrNull { it.season == next.season && it.number == next.episode }
            ?.name
        val code = playerLabel(loaded.detail, next).substringAfter(" · ")
        setUpNext(
            UpNext(
                target = next,
                label = listOfNotNull(code, name).joinToString(" · "),
            ),
        )
    }

    private fun setUpNext(upNext: UpNext?) = mutableState.update { current ->
        (current as? DetailUiState.Loaded)?.copy(upNext = upNext) ?: current
    }

    /** Every play goes through here, so starting one dismisses Up next. */
    private fun play(
        target: PlayTarget,
        label: String,
        resume: ResumePoint?,
        sourceId: String? = null,
        failedSourceId: String? = null,
    ) {
        setUpNext(null)
        playback.play(
            target = target,
            label = label,
            resume = resume,
            sourceId = sourceId,
            failedSourceId = failedSourceId,
        )
    }

    fun onMyListClicked() {
        val detail = (mutableState.value as? DetailUiState.Loaded)?.detail ?: return
        val adding = !detail.inMyList
        updateDetail { it.copy(inMyList = adding) } // optimistic; reverted below if the server refuses
        scope.launch {
            try {
                if (adding) api.addToMyList(detail.summary) else api.removeFromMyList(detail.summary)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                updateDetail { it.copy(inMyList = !adding) }
            }
        }
    }

    fun onSeasonClicked(season: Int) {
        val loaded = mutableState.value as? DetailUiState.Loaded ?: return
        if (loaded.selectedSeason == season) return
        loadEpisodes(season)
    }

    /** What Square opens the sources of: the focused episode, or the movie. Null on a show with no card focused. */
    fun sourcesTarget(): Pair<PlayTarget, String>? {
        val loaded = mutableState.value as? DetailUiState.Loaded ?: return null
        val episode = focusedEpisode
        val target = when {
            episode != null -> PlayTarget.Episode(
                tmdbId = title.tmdbId,
                season = episode.season,
                episode = episode.number,
            )
            loaded.selectedSeason == null -> PlayTarget.Movie(title.tmdbId)
            else -> return null
        }
        return target to playerLabel(loaded.detail, target)
    }

    /** Plays the release picked on the sources screen, resuming if [target] is the one in progress. */
    fun onSourcePicked(
        target: PlayTarget,
        sourceId: String,
    ) {
        val detail = (mutableState.value as? DetailUiState.Loaded)?.detail ?: return
        play(
            target = target,
            label = playerLabel(detail, target),
            resume = detail.resume?.takeIf { it.target == target },
            sourceId = sourceId,
        )
    }

    /** Picks up where it stopped if this is the episode in progress, else plays from the start. */
    fun onEpisodeClicked(episode: EpisodeSummary) {
        val detail = (mutableState.value as? DetailUiState.Loaded)?.detail ?: return
        val target = PlayTarget.Episode(
            tmdbId = detail.summary.tmdbId,
            season = episode.season,
            episode = episode.number,
        )
        play(
            target = target,
            label = "${playerLabel(detail, target)} · ${episode.name}",
            resume = detail.resume?.takeIf { it.target == target },
        )
    }

    private fun updateDetail(change: (TitleDetail) -> TitleDetail) = mutableState.update { current ->
        (current as? DetailUiState.Loaded)?.let { it.copy(detail = change(it.detail)) } ?: current
    }

    private fun load(preloaded: TitleDetail? = null) {
        if (preloaded != null) show(preloaded) else mutableState.value = DetailUiState.Loading(title)

        scope.launch {
            val detail = try {
                api.detail(title)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                // With preloaded details on screen, a failed refresh leaves them there.
                if (preloaded == null) {
                    mutableState.value = DetailUiState.Failed(
                        summary = title,
                        message = exception.message ?: "Could not reach the server",
                    )
                }
                return@launch
            }

            if (preloaded == null) {
                show(detail)
            } else {
                // Fresh progress, My List and ratings; the season and episodes on screen stay.
                mutableState.update { current ->
                    (current as? DetailUiState.Loaded)?.copy(detail = detail) ?: current
                }
            }
        }
    }

    private fun show(detail: TitleDetail) {
        // Regular seasons first; TMDB's season 0 ("Specials") is listed last.
        val firstSeason = detail.seasons.firstOrNull()?.number?.takeIf { detail.summary.type == MediaType.SHOW }
        mutableState.value = DetailUiState.Loaded(
            detail = detail,
            selectedSeason = firstSeason,
            episodes = firstSeason?.let { EpisodesState.Loading },
        )
        if (firstSeason != null) loadEpisodes(firstSeason)
        // The page opens with focus on Continue, or Play for a movie.
        (detail.resume?.target ?: PlayTarget.Movie(detail.summary.tmdbId).takeIf { firstSeason == null })
            ?.let(::searchAhead)
    }

    private fun loadEpisodes(season: Int) {
        mutableState.update { current ->
            (current as? DetailUiState.Loaded)?.copy(
                selectedSeason = season,
                episodes = EpisodesState.Loading,
            ) ?: current
        }
        episodesJob?.cancel()
        episodesJob = scope.launch {
            val episodes = try {
                EpisodesState.Loaded(
                    api.episodes(
                        showId = title.tmdbId,
                        season = season,
                    ),
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                EpisodesState.Failed(exception.message ?: "Could not load episodes")
            }
            mutableState.update { current ->
                (current as? DetailUiState.Loaded)?.copy(episodes = episodes) ?: current
            }
        }
    }
}
