package slothstream.tv

import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import slothstream.tv.data.ServerApi
import slothstream.tv.home.HomeScreen
import slothstream.tv.home.HomeViewModel
import slothstream.tv.input.GamepadNavigation
import slothstream.tv.input.GamepadReader

fun main() {
    val gamepad = GamepadReader()
    val launcher = AppLauncher(gamepad)
    val api = ServerApi()
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "SlothStream",
            state = rememberWindowState(placement = WindowPlacement.Fullscreen),
            undecorated = true,
        ) {
            val scope = rememberCoroutineScope()
            val homeViewModel = remember {
                HomeViewModel(
                    api = api,
                    scope = scope,
                )
            }
            val homeState by homeViewModel.state.collectAsStateWithLifecycle()
            GamepadNavigation(
                reader = gamepad,
                onBack = {},
            )
            HomeScreen(
                state = homeState,
                loadPoster = api::poster,
                onMoonlightClicked = { scope.launch { launcher.launchMoonlight() } },
                onRetryClicked = homeViewModel::onRetryClicked,
                onTitleClicked = {},
            )
        }
    }
}
