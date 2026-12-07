package slothstream.tv.home

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import slothstream.shared.HomeRow
import slothstream.shared.TitleSummary
import kotlinx.coroutines.flow.update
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

    /** The poster with focus and the row it sits in, so a held Triangle knows what to remove. */
    private var focused: Pair<String, TitleSummary>? = null

    fun onTitleFocusChanged(
        rowLabel: String,
        title: TitleSummary,
        isFocused: Boolean,
    ) {
        val poster = rowLabel to title
        if (isFocused) focused = poster else if (focused == poster) focused = null
    }

    /** Holding Triangle on a Continue watching poster removes it from the row until it is played again. */
    fun onRemoveFromContinueWatchingPressed() {
        val (rowLabel, title) = focused ?: return
        if (rowLabel != HomeRow.CONTINUE_WATCHING) return
        mutableState.update { current ->
            val loaded = current as? HomeUiState.Loaded ?: return@update current
            HomeUiState.Loaded(
                loaded.rows
                    .map { row -> if (row.label == rowLabel) row.copy(titles = row.titles - title) else row }
                    .filter { it.titles.isNotEmpty() },
            )
        }
        scope.launch {
            try {
                api.hideFromContinueWatching(title)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                onShown() // put the row back as the server has it
            }
        }
    }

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
