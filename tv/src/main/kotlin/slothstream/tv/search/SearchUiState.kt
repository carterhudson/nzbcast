package slothstream.tv.search

data class SearchUiState(
    val query: String = "",
    val results: SearchResults = SearchResults.Empty,
    /** Searches that led to a title, newest first, offered while the query is empty. */
    val recent: List<String> = emptyList(),
)
