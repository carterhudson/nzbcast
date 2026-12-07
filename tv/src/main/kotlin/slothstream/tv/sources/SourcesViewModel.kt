package slothstream.tv.sources

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import slothstream.shared.PlayTarget
import slothstream.tv.data.ServerApi

/** Lists the releases of one movie or episode, best first, as the server ranks them. */
class SourcesViewModel(
    private val target: PlayTarget,
    private val api: ServerApi,
    private val scope: CoroutineScope,
) {
    private val mutableState = MutableStateFlow<SourcesUiState>(SourcesUiState.Loading)
    val state: StateFlow<SourcesUiState> = mutableState.asStateFlow()

    init {
        load()
    }

    fun onRetryClicked() = load()

    private fun load() {
        mutableState.value = SourcesUiState.Loading
        scope.launch {
            mutableState.value = try {
                SourcesUiState.Loaded(api.sources(target))
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                SourcesUiState.Failed(exception.message ?: "Could not reach the server")
            }
        }
    }
}
