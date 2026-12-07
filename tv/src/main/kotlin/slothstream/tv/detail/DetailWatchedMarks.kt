package slothstream.tv.detail

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import slothstream.shared.EpisodeSummary
import slothstream.shared.PlayTarget
import slothstream.shared.SeriesWatchedChange
import slothstream.shared.TitleSummary
import slothstream.shared.WatchedChange
import slothstream.tv.data.ServerApi

/** Marks a movie, episode, season or whole show watched or unwatched from the detail page. Shares the page's [state]. */
class DetailWatchedMarks(
    private val title: TitleSummary,
    private val api: ServerApi,
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<DetailUiState>,
    /** Reloads progress once the server has the new marks. */
    private val onMarksSaved: suspend () -> Unit,
) {
    /**
     * Toggles watched on what has focus: [focusedEpisode], else [focusedSeason], else the whole title (the movie,
     * or every regular season of a show).
     */
    fun toggle(
        focusedEpisode: EpisodeSummary?,
        focusedSeason: Int?,
    ) {
        val loaded = state.value as? DetailUiState.Loaded ?: return
        // The card's own copy may be stale after an earlier toggle; the list on screen is current.
        val episode = focusedEpisode?.let { loaded.currentEpisode(it) }

        when {
            episode != null -> mark(
                WatchedChange(
                    title = title,
                    target = PlayTarget.Episode(
                        tmdbId = title.tmdbId,
                        season = episode.season,
                        episode = episode.number,
                    ),
                    watched = episode.watchedFraction < 1.0,
                ),
            )
            loaded.selectedSeason == null -> mark(
                WatchedChange(
                    title = title,
                    target = PlayTarget.Movie(title.tmdbId),
                    watched = !loaded.detail.watched,
                ),
            )
            else -> {
                val season = loaded.detail.seasons.firstOrNull { it.number == focusedSeason }
                markSeries(
                    SeriesWatchedChange(
                        title = title,
                        season = season?.number,
                        watched = if (season != null) {
                            season.watchedEpisodeCount < season.episodeCount
                        } else {
                            !loaded.detail.watched
                        },
                    ),
                )
            }
        }
    }

    /** Shows the mark at once and undoes it if the server refuses. */
    private fun mark(change: WatchedChange) {
        show(change)
        scope.launch {
            try {
                api.setWatched(change)
                onMarksSaved()
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                show(change.copy(watched = !change.watched))
            }
        }
    }

    /** Waits for the server: a season's marks are shown once they are saved. */
    private fun markSeries(change: SeriesWatchedChange) {
        scope.launch {
            try {
                api.setSeriesWatched(change)
                onMarksSaved()
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                // The marks stay as they were; pressing again retries.
            }
        }
    }

    private fun show(change: WatchedChange) = state.update { current ->
        val loaded = current as? DetailUiState.Loaded ?: return@update current

        when (val target = change.target) {
            is PlayTarget.Movie -> loaded.copy(detail = loaded.detail.copy(watched = change.watched))
            is PlayTarget.Episode -> {
                val episodes = loaded.episodes as? EpisodesState.Loaded ?: return@update current
                loaded.copy(
                    episodes = EpisodesState.Loaded(
                        episodes.episodes.map { episode ->
                            val isTarget = episode.season == target.season && episode.number == target.episode
                            if (isTarget) episode.copy(watchedFraction = if (change.watched) 1.0 else 0.0) else episode
                        },
                    ),
                )
            }
        }
    }
}

private fun DetailUiState.Loaded.currentEpisode(episode: EpisodeSummary): EpisodeSummary? =
    (episodes as? EpisodesState.Loaded)
        ?.episodes
        ?.firstOrNull { it.season == episode.season && it.number == episode.number }
