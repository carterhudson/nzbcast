package slothstream.tv.games

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import slothstream.tv.AppLauncher
import slothstream.tv.moonlight.GameApp
import slothstream.tv.moonlight.MoonlightCli
import java.io.IOException

/** Lists what the paired PC offers and streams the chosen app; Moonlight's own menus only for pairing. */
class GamesViewModel(
    private val moonlight: MoonlightCli,
    private val launcher: AppLauncher,
    private val scope: CoroutineScope,
) {
    private val mutableState = MutableStateFlow<GamesUiState>(GamesUiState.Loading)
    val state: StateFlow<GamesUiState> = mutableState.asStateFlow()

    init {
        load()
    }

    fun onGameClicked(app: GameApp) {
        scope.launch { launcher.launchMoonlight(app) }
    }

    /** Opens Moonlight's menus to pair a PC, then looks again for what it offers. */
    fun onOpenMoonlightClicked() {
        scope.launch {
            launcher.launchMoonlight()
            load()
        }
    }

    fun onRetryClicked() = load()

    private fun load() {
        mutableState.value = GamesUiState.Loading
        scope.launch {
            val host = moonlight.host()
            if (host == null) {
                mutableState.value = GamesUiState.NoHost
                return@launch
            }
            val apps = try {
                moonlight.apps(host)
            } catch (_: IOException) {
                null // no flatpak (the Mac): nothing to list with
            }
            mutableState.value = apps?.let { GamesUiState.Ready(it) } ?: GamesUiState.Offline(host)
        }
    }
}
