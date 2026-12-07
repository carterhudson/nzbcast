package slothstream.tv.detail

import slothstream.shared.EpisodeSummary

sealed interface EpisodesState {
    data object Loading : EpisodesState

    data class Loaded(val episodes: List<EpisodeSummary>) : EpisodesState

    data class Failed(val message: String) : EpisodesState
}
