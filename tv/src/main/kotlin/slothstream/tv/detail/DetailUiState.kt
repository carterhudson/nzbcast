package slothstream.tv.detail

import slothstream.shared.TitleDetail
import slothstream.shared.TitleSummary

sealed interface DetailUiState {
    /** Shows what the home row already knows while the full detail loads. */
    data class Loading(val summary: TitleSummary) : DetailUiState

    /** selectedSeason and episodes are null for movies. */
    data class Loaded(
        val detail: TitleDetail,
        val playStatus: PlayStatus = PlayStatus.Idle,
        val selectedSeason: Int? = null,
        val episodes: EpisodesState? = null,
        /** Offered when an episode finishes and the show has another. */
        val upNext: UpNext? = null,
    ) : DetailUiState

    data class Failed(
        val summary: TitleSummary,
        val message: String,
    ) : DetailUiState
}
