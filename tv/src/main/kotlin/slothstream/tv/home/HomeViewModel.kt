package slothstream.tv.home

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import slothstream.tv.data.ServerApi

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

    /** Refreshes rows that change elsewhere (Continue watching, My List) without showing Loading again. */
    fun onShown() {
        if (mutableState.value !is HomeUiState.Loaded) return
        scope.launch {
            try {
                mutableState.value = HomeUiState.Loaded(api.home().rows)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                // keep the rows already on screen
            }
        }
    }

    private fun load() {
        mutableState.value = HomeUiState.Loading
        scope.launch {
            mutableState.value = try {
                HomeUiState.Loaded(api.home().rows)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                HomeUiState.Failed(exception.message ?: "Could not reach the server")
            }
        }
    }
}
