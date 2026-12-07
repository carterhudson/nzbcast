package slothstream.tv.detail

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import slothstream.shared.EpisodeSummary
import slothstream.shared.MediaType
import slothstream.shared.PlayResult
import slothstream.shared.PlayTarget
import slothstream.shared.TitleSummary
import slothstream.shared.ProgressReport
import slothstream.shared.ResumePoint
import slothstream.shared.WatchedChange
import slothstream.shared.SeriesWatchedChange
import slothstream.tv.player.StartPosition
import slothstream.shared.TitleDetail
import slothstream.tv.player.PlaybackPosition
import slothstream.tv.data.ServerApi

class DetailViewModel(
    private val title: TitleSummary,
    private val api: ServerApi,
    private val scope: CoroutineScope,
    /** Details the previous screen already has, shown at once (so the page can animate in) while a fresh copy loads. */
    preloaded: TitleDetail? = null,
) {
    private val mutableState = MutableStateFlow<DetailUiState>(DetailUiState.Loading(title))
    val state: StateFlow<DetailUiState> = mutableState.asStateFlow()

    private val effectChannel = Channel<DetailEffect>(Channel.BUFFERED)
    val effects: Flow<DetailEffect> = effectChannel.receiveAsFlow()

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
    }

    /** The season tab with focus, so a held Cross can mark a whole season. */
    private var focusedSeason: Int? = null

    fun onSeasonFocusChanged(
        season: Int,
        focused: Boolean,
    ) {
        if (focused) focusedSeason = season else if (focusedSeason == season) focusedSeason = null
    }

    /**
     * A held Cross toggles watched on what has focus: an episode card, a season tab, or otherwise the whole title
     * (the movie, or every regular season of a show).
     */
    fun onToggleWatchedPressed() {
        val loaded = mutableState.value as? DetailUiState.Loaded ?: return
        val episode = focusedEpisode
        if (episode == null && loaded.selectedSeason != null) {
            val season = focusedSeason?.let { number -> loaded.detail.seasons.firstOrNull { it.number == number } }
            setSeriesWatched(
                SeriesWatchedChange(
                    title = title,
                    season = season?.number,
                    watched = if (season != null) season.watchedEpisodeCount < season.episodeCount else !loaded.detail.watched,
                ),
            )
            return
        }
        val change = when {
            episode != null -> WatchedChange(
                title = title,
                target = PlayTarget.Episode(
                    tmdbId = title.tmdbId,
                    season = episode.season,
                    episode = episode.number,
                ),
                watched = episode.watchedFraction < 1.0,
            )
            loaded.selectedSeason == null -> WatchedChange(
                title = title,
                target = PlayTarget.Movie(title.tmdbId),
                watched = !loaded.detail.watched,
            )
            else -> return
        }
        showWatched(change)
        scope.launch {
            try {
                api.setWatched(change)
                refreshProgress()
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                showWatched(change.copy(watched = !change.watched))
            }
        }
    }

    private fun setSeriesWatched(change: SeriesWatchedChange) {
        scope.launch {
            try {
                api.setSeriesWatched(change)
                refreshProgress()
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                // The marks stay as they were; pressing again retries.
            }
        }
    }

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

    private fun showWatched(change: WatchedChange) {
        when (val target = change.target) {
            is PlayTarget.Movie -> updateDetail { it.copy(watched = change.watched) }
            is PlayTarget.Episode -> mutableState.update { current ->
                val loaded = current as? DetailUiState.Loaded ?: return@update current
                val episodes = loaded.episodes as? EpisodesState.Loaded ?: return@update current
                loaded.copy(
                    episodes = EpisodesState.Loaded(
                        episodes.episodes.map { episode ->
                            if (episode.season != target.season || episode.number != target.episode) return@map episode
                            episode.copy(watchedFraction = if (change.watched) 1.0 else 0.0)
                                .also { if (focusedEpisode == episode) focusedEpisode = it }
                        },
                    ),
                )
            }
        }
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

    /** Saves where playback stopped, then refreshes the resume point and episode progress. */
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

    fun onPlaybackEnded(
        target: PlayTarget,
        sourceId: String,
        position: PlaybackPosition,
    ) {
        scope.launch {
            val reported = reportProgress(
                target = target,
                sourceId = sourceId,
                position = position,
            )

            if (reported) refreshProgress()
        }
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

    /** Plays [target]; with a [resume] point, asks for its release first and starts where it stopped. */
    private fun play(
        target: PlayTarget,
        label: String,
        resume: ResumePoint?,
        sourceId: String? = null,
    ) {
        val loaded = mutableState.value as? DetailUiState.Loaded ?: return
        if (loaded.playStatus is PlayStatus.Finding) return
        setPlayStatus(PlayStatus.Finding(target))
        scope.launch {
            val result = try {
                api.play(
                    target = target,
                    preferredSourceId = resume?.sourceId,
                    sourceId = sourceId,
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                PlayResult.Failed(
                    reason = exception.message ?: "Could not reach the server",
                    tried = emptyList(),
                )
            }
            when (result) {
                is PlayResult.Started -> {
                    setPlayStatus(PlayStatus.Idle)
                    effectChannel.send(
                        DetailEffect.StartPlayer(
                            streamUrl = result.streamUrl,
                            title = label,
                            target = target,
                            sourceId = result.source.id,
                            start = resume?.let { resumeStart(it, playedSourceId = result.source.id) }
                                ?: StartPosition.AtSeconds(0.0),
                            anime = (mutableState.value as? DetailUiState.Loaded)?.detail?.anime == true,
                            languageCodes = result.languageCodes,
                        ),
                    )
                }
                is PlayResult.Failed -> setPlayStatus(
                    PlayStatus.Failed(
                        target = target,
                        message = if (result.tried.isEmpty()) result.reason else "No working release (${result.tried.size} tried)",
                    ),
                )
            }
        }
    }

    private fun updateDetail(change: (TitleDetail) -> TitleDetail) = mutableState.update { current ->
        (current as? DetailUiState.Loaded)?.let { it.copy(detail = change(it.detail)) } ?: current
    }

    private fun setPlayStatus(status: PlayStatus) = mutableState.update { current ->
        (current as? DetailUiState.Loaded)?.copy(playStatus = status) ?: current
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

/** "Frieren" for a movie, "Frieren · S01E08" for an episode. */
private fun playerLabel(
    detail: TitleDetail,
    target: PlayTarget,
): String = when (target) {
    is PlayTarget.Movie -> detail.summary.name
    is PlayTarget.Episode -> "${detail.summary.name} · S%02dE%02d".format(target.season, target.episode)
}
