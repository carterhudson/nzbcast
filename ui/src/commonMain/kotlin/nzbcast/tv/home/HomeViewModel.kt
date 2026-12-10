package nzbcast.tv.home

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import nzbcast.shared.HomeRow
import nzbcast.shared.TitleDetail
import nzbcast.shared.TitleSummary
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.flow.update
import nzbcast.tv.data.ServerApi

/** How long focus rests on a poster before its details load into the header. */
private val HERO_DELAY = 300.milliseconds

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

    private var heroJob: Job? = null
    // Only touched on the main thread, where this view model's scope runs.
    private val details = mutableMapOf<TitleSummary, TitleDetail>()

    fun onTitleFocusChanged(
        rowLabel: String,
        title: TitleSummary,
        isFocused: Boolean,
    ) {
        val poster = rowLabel to title
        if (isFocused) focused = poster else if (focused == poster) focused = null
        if (isFocused) showHero(title)
    }

    /** Details already fetched for the header, so the detail page can open with them. */
    fun cachedDetail(title: TitleSummary): TitleDetail? = details[title]

    /** Shows [title]'s details at the top once focus has rested on it briefly, so scrolling past fetches nothing. */
    private fun showHero(title: TitleSummary) {
        heroJob?.cancel()
        heroJob = scope.launch {
            delay(HERO_DELAY)
            val detail = details[title] ?: try {
                api
                    .detail(title)
                    .also { details[title] = it }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                return@launch // the header keeps the previous title
            }

            mutableState.update { current ->
                (current as? HomeUiState.Loaded)?.copy(hero = detail) ?: current
            }
        }
    }

    /** Holding Triangle on a Continue watching poster removes it from the row until it is played again. */
    fun onRemoveFromContinueWatchingPressed() {
        val [rowLabel, title] = focused ?: return
        if (rowLabel != HomeRow.CONTINUE_WATCHING) return
        mutableState.update { current ->
            val loaded = current as? HomeUiState.Loaded ?: return@update current
            loaded.copy(
                rows = loaded.rows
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
                val rows = api.home().rows
                mutableState.update { current ->
                    (current as? HomeUiState.Loaded)?.copy(rows = rows) ?: HomeUiState.Loaded(rows)
                }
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
