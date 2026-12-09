package slothstream.tv.games

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import slothstream.tv.AppLauncher
import slothstream.tv.moonlight.GameApp
import slothstream.tv.moonlight.MoonlightCli
import slothstream.tv.moonlight.PairedHost
import java.io.IOException

/** Lists what the paired PC offers and streams the chosen app; Moonlight's own menus only for pairing. */
class GamesViewModel(
    private val moonlight: MoonlightCli,
    private val pairedHost: PairedHost,
    private val launcher: AppLauncher,
    private val scope: CoroutineScope,
) {
    private val mutableState = MutableStateFlow<GamesUiState>(GamesUiState.Loading)
    val state: StateFlow<GamesUiState> = mutableState.asStateFlow()

    init {
        load()
    }

    fun onGameClicked(app: GameApp) {
        scope.launch {
            launcher.launchMoonlight(app)
            refreshRunning()
        }
    }

    /** Closes the app the PC is running, as Moonlight's Quit session does. */
    fun onQuitSessionClicked() {
        val ready = mutableState.value as? GamesUiState.Ready ?: return
        if (ready.quitting) return
        mutableState.value = ready.copy(quitting = true)
        scope.launch {
            pairedHost.quitRunningApp()
            refreshRunning()
        }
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
            if (apps == null) {
                mutableState.value = GamesUiState.Offline(host)
                return@launch
            }
            mutableState.value = GamesUiState.Ready(
                apps = apps,
                running = apps.running(pairedHost.runningAppId()),
            )
        }
    }

    private suspend fun refreshRunning() {
        val runningId = pairedHost.runningAppId()
        val ready = mutableState.value as? GamesUiState.Ready ?: return
        mutableState.value = ready.copy(
            running = ready.apps.running(runningId),
            quitting = false,
        )
    }
}

private fun List<GameApp>.running(id: Int?): GameApp? = id?.let { running -> firstOrNull { it.id == running } }
