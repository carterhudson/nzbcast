package slothstream.tv.home

import slothstream.shared.HomeRow
import slothstream.shared.TitleDetail

sealed interface HomeUiState {
    data object Loading : HomeUiState

    /** [hero]: the details of the poster focus rests on, shown at the top of the screen. */
    data class Loaded(
        val rows: List<HomeRow>,
        val hero: TitleDetail? = null,
    ) : HomeUiState

    data class Failed(val message: String) : HomeUiState
}
