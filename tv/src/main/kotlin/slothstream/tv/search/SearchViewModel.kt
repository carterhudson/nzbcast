package slothstream.tv.search

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import slothstream.tv.data.ServerApi

@OptIn(FlowPreview::class)
class SearchViewModel(
    private val api: ServerApi,
    private val scope: CoroutineScope,
    private val recentSearches: RecentSearches,
) {
    private val mutableState = MutableStateFlow(SearchUiState(recent = recentSearches.all()))
    val state: StateFlow<SearchUiState> = mutableState.asStateFlow()

    init {
        scope.launch {
            // Search once typing pauses; collectLatest drops a request the next keystroke made stale.
            mutableState.map { it.query.trim() }
                .distinctUntilChanged()
                .debounce(400)
                .collectLatest { query -> search(query) }
        }
    }

    fun onKeyClicked(key: Char) = mutableState.update { it.copy(query = it.query + key) }

    fun onDeleteClicked() = mutableState.update { it.copy(query = it.query.dropLast(1)) }

    fun onClearClicked() = mutableState.update { it.copy(query = "") }

    fun onRecentClicked(query: String) = mutableState.update { it.copy(query = query) }

    /** A result was opened, so its query is worth offering again. */
    fun onResultOpened() {
        val query = mutableState.value.query.trim()
        if (query.isEmpty()) return
        val recent = recentSearches.add(query)
        mutableState.update { it.copy(recent = recent) }
    }

    /** Replaces the query with one typed or dictated on the phone remote page. */
    fun onRemoteQuery(text: String) = mutableState.update { it.copy(query = text) }

    private suspend fun search(query: String) {
        if (query.length < 2) return setResults(SearchResults.Empty)
        setResults(SearchResults.Loading)
        setResults(
            try {
                SearchResults.Found(api.search(query))
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                SearchResults.Failed(exception.message ?: "Could not reach the server")
            },
        )
    }

    private fun setResults(results: SearchResults) = mutableState.update { it.copy(results = results) }
}
