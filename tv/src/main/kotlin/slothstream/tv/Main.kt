package slothstream.tv

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import slothstream.tv.input.PadButton
import slothstream.tv.player.MpvRemote
import slothstream.tv.search.SearchScreen
import slothstream.tv.search.SearchViewModel

sealed interface Screen {
    /** Identifies the screen's saved state; a detail screen per title. */
    val stateKey: String
        get() = when (this) {
            Home -> "home"
            Search -> "search"
            is Detail -> "detail-${title.type}-${title.tmdbId}"
        }

    data object Home : Screen

    data object Search : Screen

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
            val backStack = remember { mutableStateListOf<Screen>(Screen.Home) }
            // Keeps each screen's saveable state (scroll positions, last focused item) while it is under another.
            val screenStates = rememberSaveableStateHolder()
            val searchViewModel = remember {
                SearchViewModel(
                    api = api,
                    scope = scope,
                )
            }
            val homeViewModel = remember {
                HomeViewModel(
                    api = api,
                    scope = scope,
                )
            }
            // The screen in front decides what Triangle and Square do.
            var screenShortcut by remember { mutableStateOf<(PadButton) -> Boolean>({ false }) }
            GamepadNavigation(
                reader = gamepad,
                player = player,
                onBack = { if (backStack.size > 1) screenStates.removeState(backStack.removeLast().stateKey) },
                onShortcut = { button -> screenShortcut(button) },
            )
            TvDensity {
                val current = backStack.last()
                screenStates.SaveableStateProvider(current.stateKey) {
                when (current) {
                    Screen.Home -> {
                        val homeState by homeViewModel.state.collectAsStateWithLifecycle()
                        // Continue watching and My List change on other screens; refresh whenever Home shows.
                        LaunchedEffect(Unit) { homeViewModel.onShown() }
                        DisposableEffect(Unit) {
                            screenShortcut = { button ->
                                (button == PadButton.NORTH_HELD).also { held ->
                                    if (held) homeViewModel.onRemoveFromContinueWatchingPressed()
                                }
                            }
                            onDispose { screenShortcut = { false } }
                        }
                        HomeScreen(
                            state = homeState,
                            loadPoster = api::image,
                            onSearchClicked = { backStack += Screen.Search },
                            onMoonlightClicked = { scope.launch { launcher.launchMoonlight() } },
                            onRetryClicked = homeViewModel::onRetryClicked,
                            onTitleClicked = { backStack += Screen.Detail(it) },
                            onTitleFocusChanged = homeViewModel::onTitleFocusChanged,
                        )
                    }
                    Screen.Search -> {
                        DisposableEffect(Unit) {
                            screenShortcut = { button ->
                                when (button) {
                                    PadButton.NORTH -> true.also { searchViewModel.onKeyClicked(' ') }
                                    PadButton.WEST -> true.also { searchViewModel.onDeleteClicked() }
                                    else -> false
                                }
                            }
                            onDispose { screenShortcut = { false } }
                        }
                        val searchState by searchViewModel.state.collectAsStateWithLifecycle()
                        SearchScreen(
                            state = searchState,
                            loadPoster = api::image,
                            onKeyClicked = searchViewModel::onKeyClicked,
                            onSpaceClicked = { searchViewModel.onKeyClicked(' ') },
                            onDeleteClicked = searchViewModel::onDeleteClicked,
                            onClearClicked = searchViewModel::onClearClicked,
                            onTitleClicked = { backStack += Screen.Detail(it) },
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
                        DisposableEffect(detailViewModel) {
                            screenShortcut = { button ->
                                (button == PadButton.CONFIRM_HELD).also { held ->
                                    if (held) detailViewModel.onToggleWatchedPressed()
                                }
                            }
                            onDispose { screenShortcut = { false } }
                        }
                        LaunchedEffect(detailViewModel) {
                            detailViewModel.effects.collect { effect ->
                                when (effect) {
                                    is DetailEffect.StartPlayer -> launcher.launchPlayer(
                                        streamUrl = effect.streamUrl,
                                        title = effect.title,
                                        start = effect.start,
                                    )?.let { position ->
                                        detailViewModel.onPlaybackEnded(
                                            target = effect.target,
                                            sourceId = effect.sourceId,
                                            position = position,
                                        )
                                    }
                                }
                            }
                        }
                        DetailScreen(
                            state = detailState,
                            loadImage = api::image,
                            onPlayClicked = detailViewModel::onPlayClicked,
                            onContinueClicked = detailViewModel::onContinueClicked,
                            onMyListClicked = detailViewModel::onMyListClicked,
                            onRetryClicked = detailViewModel::onRetryClicked,
                            onSeasonClicked = detailViewModel::onSeasonClicked,
                            onEpisodeClicked = detailViewModel::onEpisodeClicked,
                            onEpisodeFocusChanged = detailViewModel::onEpisodeFocusChanged,
                            onSeasonFocusChanged = detailViewModel::onSeasonFocusChanged,
                        )
                    }
                }
                }
            }
        }
    }
}
