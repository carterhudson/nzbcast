package slothstream.tv.search

import slothstream.shared.TitleSummary

sealed interface SearchResults {
    data object Empty : SearchResults

    data object Loading : SearchResults

    data class Found(val titles: List<TitleSummary>) : SearchResults

    data class Failed(val message: String) : SearchResults
}
