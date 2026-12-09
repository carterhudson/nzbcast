package nzbcast.tv.games

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nzbcast.tv.AppLauncher
import nzbcast.tv.moonlight.MoonlightCli
import nzbcast.tv.moonlight.PairedHost
import nzbcast.tv.ui.rememberViewModelScope

/** Moonlight streams full screen over the app; this screen is there again when the session ends. */
@Composable
fun GamesRoute(launcher: AppLauncher) {
    val scope = rememberViewModelScope()
    val moonlight = remember { MoonlightCli() }
    val viewModel = remember {
        GamesViewModel(
            moonlight = moonlight,
            pairedHost = PairedHost(),
            launcher = launcher,
            scope = scope,
        )
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    GamesScreen(
        state = state,
        loadBoxArt = moonlight::boxArt,
        onGameClicked = viewModel::onGameClicked,
        onQuitSessionClicked = viewModel::onQuitSessionClicked,
        onRetryClicked = viewModel::onRetryClicked,
        onOpenMoonlightClicked = viewModel::onOpenMoonlightClicked,
    )
}
