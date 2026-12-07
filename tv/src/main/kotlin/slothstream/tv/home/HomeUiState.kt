package slothstream.tv.home

import slothstream.shared.HomeRow

sealed interface HomeUiState {
    data object Loading : HomeUiState

    data class Loaded(val rows: List<HomeRow>) : HomeUiState

    data class Failed(val message: String) : HomeUiState
}
