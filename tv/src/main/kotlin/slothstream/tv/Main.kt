package slothstream.tv

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import slothstream.shared.TitleSummary
import slothstream.tv.data.ServerApi
import slothstream.tv.detail.DetailEffect
import slothstream.tv.detail.DetailScreen
import slothstream.tv.detail.DetailViewModel
import slothstream.tv.home.HomeScreen
import slothstream.tv.home.HomeViewModel
import slothstream.tv.input.GamepadNavigation
import slothstream.tv.input.GamepadReader
import slothstream.tv.player.MpvRemote

sealed interface Screen {
    data object Home : Screen

    data class Detail(val title: TitleSummary) : Screen
}

fun main() {
    val gamepad = GamepadReader()
    val player = MpvRemote()
    val launcher = AppLauncher(
        gamepad = gamepad,
        player = player,
    )
    val api = ServerApi()
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "SlothStream",
            state = rememberWindowState(placement = WindowPlacement.Fullscreen),
            undecorated = true,
        ) {
            val scope = rememberCoroutineScope()
            // ponytail: a single back step; becomes a stack when screens nest deeper than home -> detail.
            var screen by remember { mutableStateOf<Screen>(Screen.Home) }
            val homeViewModel = remember {
                HomeViewModel(
                    api = api,
                    scope = scope,
                )
            }
            GamepadNavigation(
                reader = gamepad,
                player = player,
                onBack = { screen = Screen.Home },
            )
            TvDensity {
                when (val current = screen) {
                    Screen.Home -> {
                        val homeState by homeViewModel.state.collectAsStateWithLifecycle()
                        HomeScreen(
                            state = homeState,
                            loadPoster = api::image,
                            onMoonlightClicked = { scope.launch { launcher.launchMoonlight() } },
                            onRetryClicked = homeViewModel::onRetryClicked,
                            onTitleClicked = { screen = Screen.Detail(it) },
                        )
                    }
                    is Screen.Detail -> {
                        val detailViewModel = remember(current.title) {
                            DetailViewModel(
                                title = current.title,
                                api = api,
                                scope = scope,
                            )
                        }
                        val detailState by detailViewModel.state.collectAsStateWithLifecycle()
                        LaunchedEffect(detailViewModel) {
                            detailViewModel.effects.collect { effect ->
                                when (effect) {
                                    is DetailEffect.StartPlayer -> launcher.launchPlayer(
                                        streamUrl = effect.streamUrl,
                                        title = effect.title,
                                    )
                                }
                            }
                        }
                        DetailScreen(
                            state = detailState,
                            loadImage = api::image,
                            onPlayClicked = detailViewModel::onPlayClicked,
                            onRetryClicked = detailViewModel::onRetryClicked,
                        )
                    }
                }
            }
        }
    }
}
