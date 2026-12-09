package slothstream.tv.games

import slothstream.tv.moonlight.GameApp

sealed interface GamesUiState {
    data object Loading : GamesUiState

    data class Ready(
        val apps: List<GameApp>,
        /** The app the PC is running, left there by an ended stream or started from another device. */
        val running: GameApp? = null,
        val quitting: Boolean = false,
    ) : GamesUiState

    /** Moonlight has not paired with a PC yet; that happens in its own menus. */
    data object NoHost : GamesUiState

    /** The paired PC did not answer: asleep, off, or Sunshine not running. */
    data class Offline(val host: String) : GamesUiState
}
