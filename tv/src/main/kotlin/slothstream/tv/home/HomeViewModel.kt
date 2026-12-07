package slothstream.tv.home

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import slothstream.shared.TitleSummary
import slothstream.tv.data.ServerApi

sealed interface HomeUiState {
    data object Loading : HomeUiState

    data class Loaded(val trending: List<TitleSummary>) : HomeUiState

    data class Failed(val message: String) : HomeUiState
}

// ponytail: plain class on an injected scope; switch to the lifecycle ViewModel once there is navigation to outlive.
class HomeViewModel(
    private val api: ServerApi,
    private val scope: CoroutineScope,
) {
    private val mutableState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val state: StateFlow<HomeUiState> = mutableState.asStateFlow()

    init {
        load()
    }

    fun onRetryClicked() = load()

    private fun load() {
        mutableState.value = HomeUiState.Loading
        scope.launch {
            mutableState.value = try {
                HomeUiState.Loaded(api.home().trending)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                HomeUiState.Failed(exception.message ?: "Could not reach the server")
            }
        }
    }
}
