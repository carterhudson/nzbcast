package slothstream.tv.sources

import slothstream.shared.Source

sealed interface SourcesUiState {
    data object Loading : SourcesUiState

    data class Loaded(val sources: List<Source>) : SourcesUiState

    data class Failed(val message: String) : SourcesUiState
}
