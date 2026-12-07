package slothstream.tv

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.awt.AWTEvent
import java.awt.Toolkit
import java.awt.event.AWTEventListener
import java.awt.event.KeyEvent
import java.awt.event.MouseEvent
import kotlinx.coroutines.CancellationException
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
import slothstream.tv.pairing.Bluetoothctl
import slothstream.tv.pairing.PairingScreen
import slothstream.tv.pairing.PairingViewModel
import slothstream.tv.player.MpvRemote
import slothstream.tv.search.SearchScreen
import slothstream.tv.search.SearchViewModel
import slothstream.tv.settings.AudioOutput
import slothstream.tv.settings.SettingsScreen
import slothstream.tv.settings.SettingsViewModel
import slothstream.tv.sources.SourcesScreen
import slothstream.tv.sources.SourcesViewModel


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
            // Detail view models outlive their screen while it sits under another (the sources list), so Back
            // returns to the same page and a picked source plays through it.
            val detailViewModels = remember { mutableMapOf<Screen.Detail, DetailViewModel>() }
            fun goBack() {
                if (backStack.size <= 1) return
                val leaving = backStack.removeLast()
                screenStates.removeState(leaving.stateKey)
                if (leaving is Screen.Detail && leaving !in backStack) detailViewModels.remove(leaving)
            }
            // Keyboard and mouse, at the box or over VNC: Escape or a right click goes back.
            DisposableEffect(Unit) {
                val listener = AWTEventListener { event ->
                    val back = when (event) {
                        is KeyEvent -> event.id == KeyEvent.KEY_PRESSED && event.keyCode == KeyEvent.VK_ESCAPE
                        is MouseEvent -> event.id == MouseEvent.MOUSE_PRESSED && event.button == MouseEvent.BUTTON3
                        else -> false
                    }
                    if (back) goBack()
                }
                val toolkit = Toolkit.getDefaultToolkit()
                toolkit.addAWTEventListener(
                    listener,
                    AWTEvent.KEY_EVENT_MASK or AWTEvent.MOUSE_EVENT_MASK,
                )
                onDispose { toolkit.removeAWTEventListener(listener) }
            }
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
                onBack = { goBack() },
                onShortcut = { button -> screenShortcut(button) },
            )
            // A fresh install has no keys yet; start on Settings so the form's address is on screen.
            LaunchedEffect(Unit) {
                val configured = try {
                    api.isConfigured()
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    true // server down: Home shows the error and Retry
                }
                if (!configured) backStack += Screen.Settings
            }
            // Pairing (opened from Settings) closes by itself once a controller connects.
            val padConnected by gamepad.connected.collectAsStateWithLifecycle()
            LaunchedEffect(padConnected) {
                if (padConnected && backStack.last() == Screen.Pairing) goBack()
            }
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
                            onSettingsClicked = { backStack += Screen.Settings },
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
                        val detailViewModel = detailViewModels.getOrPut(current) {
                            DetailViewModel(
                                title = current.title,
                                api = api,
                                scope = scope,
                            )
                        }
                        val detailState by detailViewModel.state.collectAsStateWithLifecycle()
                        DisposableEffect(detailViewModel) {
                            screenShortcut = { button ->
                                when (button) {
                                    PadButton.CONFIRM_HELD -> true.also { detailViewModel.onToggleWatchedPressed() }
                                    PadButton.WEST -> true.also {
                                        detailViewModel.sourcesTarget()?.let { (target, label) ->
                                            backStack += Screen.Sources(
                                                title = current.title,
                                                target = target,
                                                label = label,
                                            )
                                        }
                                    }
                                    else -> false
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
                                        anime = effect.anime,
                                        languageCodes = effect.languageCodes,
                                        onProgress = { position ->
                                            detailViewModel.onPlaybackProgress(
                                                target = effect.target,
                                                sourceId = effect.sourceId,
                                                position = position,
                                            )
                                        },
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
                    Screen.Settings -> {
                        val settingsViewModel = remember {
                            SettingsViewModel(
                                settingsUrl = api.settingsUrl,
                                audioOutput = AudioOutput(),
                                scope = scope,
                            )
                        }
                        val settingsState by settingsViewModel.state.collectAsStateWithLifecycle()
                        SettingsScreen(
                            state = settingsState,
                            onAudioClicked = settingsViewModel::onAudioClicked,
                            onPairControllerClicked = { backStack += Screen.Pairing },
                        )
                    }
                    Screen.Pairing -> {
                        val pairingScope = rememberCoroutineScope() // scanning stops when the screen closes
                        val pairingViewModel = remember {
                            PairingViewModel(
                                bluetooth = Bluetoothctl(),
                                scope = pairingScope,
                            )
                        }
                        val pairingState by pairingViewModel.state.collectAsStateWithLifecycle()
                        PairingScreen(pairingState)
                    }
                    is Screen.Sources -> {
                        val sourcesViewModel = remember(current) {
                            SourcesViewModel(
                                target = current.target,
                                api = api,
                                scope = scope,
                            )
                        }
                        val sourcesState by sourcesViewModel.state.collectAsStateWithLifecycle()
                        SourcesScreen(
                            label = current.label,
                            state = sourcesState,
                            onSourceClicked = { source ->
                                goBack()
                                detailViewModels[Screen.Detail(current.title)]?.onSourcePicked(
                                    target = current.target,
                                    sourceId = source.id,
                                )
                            },
                            onRetryClicked = sourcesViewModel::onRetryClicked,
                        )
                    }
                }
                }
            }
        }
    }
}
