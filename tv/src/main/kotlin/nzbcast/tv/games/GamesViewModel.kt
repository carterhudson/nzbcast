package nzbcast.tv.games

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import nzbcast.tv.AppLauncher
import nzbcast.tv.moonlight.GameApp
import nzbcast.tv.moonlight.PairedHost

/** Lists what the paired PC offers and streams the chosen app; Moonlight's own menus only for pairing. */
class GamesViewModel(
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
            val host = pairedHost.hostName()
            if (host == null) {
                mutableState.value = GamesUiState.NoHost
                return@launch
            }
            val apps = pairedHost.apps(host)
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
