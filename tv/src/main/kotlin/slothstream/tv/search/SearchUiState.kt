package slothstream.tv.search

data class SearchUiState(
    val query: String = "",
    val results: SearchResults = SearchResults.Empty,
)
