package slothstream.tv.detail

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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

sealed interface DetailUiState {
    /** Shows what the home row already knows while the full detail loads. */
    data class Loading(val summary: TitleSummary) : DetailUiState

    data class Loaded(
        val detail: TitleDetail,
        val playStatus: PlayStatus = PlayStatus.Idle,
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

    fun onPlayClicked() {
        val loaded = mutableState.value as? DetailUiState.Loaded ?: return
        if (loaded.playStatus == PlayStatus.Finding) return
        setPlayStatus(PlayStatus.Finding)
        scope.launch {
            val result = try {
                api.play(loaded.detail.playTarget())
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
                            title = loaded.detail.summary.name,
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
            mutableState.value = try {
                DetailUiState.Loaded(api.detail(title))
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                DetailUiState.Failed(
                    summary = title,
                    message = exception.message ?: "Could not reach the server",
                )
            }
        }
    }
}

// ponytail: shows always start at the first episode of the first regular season until watch progress exists.
private fun TitleDetail.playTarget(): PlayTarget = when (summary.type) {
    MediaType.MOVIE -> PlayTarget.Movie(summary.tmdbId)
    MediaType.SHOW -> PlayTarget.Episode(
        tmdbId = summary.tmdbId,
        season = seasons.firstOrNull { it.number > 0 }?.number ?: 1,
        episode = 1,
    )
}
