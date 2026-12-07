package slothstream.tv.detail

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import slothstream.shared.TitleDetail
import slothstream.shared.TitleSummary
import slothstream.tv.data.ServerApi

sealed interface DetailUiState {
    /** Shows what the home row already knows while the full detail loads. */
    data class Loading(val summary: TitleSummary) : DetailUiState

    data class Loaded(val detail: TitleDetail) : DetailUiState

    data class Failed(
        val summary: TitleSummary,
        val message: String,
    ) : DetailUiState
}

class DetailViewModel(
    private val title: TitleSummary,
    private val api: ServerApi,
    private val scope: CoroutineScope,
) {
    private val mutableState = MutableStateFlow<DetailUiState>(DetailUiState.Loading(title))
    val state: StateFlow<DetailUiState> = mutableState.asStateFlow()

    init {
        load()
    }

    fun onRetryClicked() = load()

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
