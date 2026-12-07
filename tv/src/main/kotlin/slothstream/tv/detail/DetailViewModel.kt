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
import slothstream.shared.TitleDetail
import slothstream.shared.TitleSummary
import slothstream.tv.data.ServerApi

sealed interface PlayStatus {
    data object Idle : PlayStatus

    data object Finding : PlayStatus

    data class Failed(val message: String) : PlayStatus
}

sealed interface EpisodesState {
    data object Loading : EpisodesState

    data class Loaded(val episodes: List<EpisodeSummary>) : EpisodesState

    data class Failed(val message: String) : EpisodesState
}

sealed interface DetailUiState {
    /** Shows what the home row already knows while the full detail loads. */
    data class Loading(val summary: TitleSummary) : DetailUiState

    /** selectedSeason and episodes are null for movies. */
    data class Loaded(
        val detail: TitleDetail,
        val playStatus: PlayStatus = PlayStatus.Idle,
        val selectedSeason: Int? = null,
        val episodes: EpisodesState? = null,
    ) : DetailUiState

    data class Failed(
        val summary: TitleSummary,
        val message: String,
    ) : DetailUiState
}

sealed interface DetailEffect {
    data class StartPlayer(
        val streamUrl: String,
        val title: String,
    ) : DetailEffect
}

class DetailViewModel(
    private val title: TitleSummary,
    private val api: ServerApi,
    private val scope: CoroutineScope,
) {
    private val mutableState = MutableStateFlow<DetailUiState>(DetailUiState.Loading(title))
    val state: StateFlow<DetailUiState> = mutableState.asStateFlow()

    private val effectChannel = Channel<DetailEffect>(Channel.BUFFERED)
    val effects: Flow<DetailEffect> = effectChannel.receiveAsFlow()

    init {
        load()
    }

    fun onRetryClicked() = load()

    private var episodesJob: Job? = null

    /** Movies only; shows play from their episode cards. */
    fun onPlayClicked() {
        val detail = (mutableState.value as? DetailUiState.Loaded)?.detail ?: return
        play(
            target = PlayTarget.Movie(detail.summary.tmdbId),
            label = detail.summary.name,
        )
    }

    fun onSeasonClicked(season: Int) {
        val loaded = mutableState.value as? DetailUiState.Loaded ?: return
        if (loaded.selectedSeason == season) return
        loadEpisodes(season)
    }

    fun onEpisodeClicked(episode: EpisodeSummary) {
        val detail = (mutableState.value as? DetailUiState.Loaded)?.detail ?: return
        play(
            target = PlayTarget.Episode(
                tmdbId = detail.summary.tmdbId,
                season = episode.season,
                episode = episode.number,
            ),
            label = "${detail.summary.name} · S%02dE%02d · %s".format(episode.season, episode.number, episode.name),
        )
    }

    private fun play(
        target: PlayTarget,
        label: String,
    ) {
        val loaded = mutableState.value as? DetailUiState.Loaded ?: return
        if (loaded.playStatus == PlayStatus.Finding) return
        setPlayStatus(PlayStatus.Finding)
        scope.launch {
            val result = try {
                api.play(target)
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
                        ),
                    )
                }
                is PlayResult.Failed -> setPlayStatus(
                    PlayStatus.Failed(
                        if (result.tried.isEmpty()) result.reason else "${result.tried.size} releases failed: ${result.reason}",
                    ),
                )
            }
        }
    }

    private fun setPlayStatus(status: PlayStatus) = mutableState.update { current ->
        (current as? DetailUiState.Loaded)?.copy(playStatus = status) ?: current
    }

    private fun load() {
        mutableState.value = DetailUiState.Loading(title)
        scope.launch {
            val detail = try {
                api.detail(title)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                mutableState.value = DetailUiState.Failed(
                    summary = title,
                    message = exception.message ?: "Could not reach the server",
                )
                return@launch
            }
            // Regular seasons first; TMDB's season 0 ("Specials") is listed last.
            val firstSeason = detail.seasons.firstOrNull()?.number?.takeIf { detail.summary.type == MediaType.SHOW }
            mutableState.value = DetailUiState.Loaded(
                detail = detail,
                selectedSeason = firstSeason,
                episodes = firstSeason?.let { EpisodesState.Loading },
            )
            if (firstSeason != null) loadEpisodes(firstSeason)
        }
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
