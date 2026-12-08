package slothstream.tv

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import slothstream.tv.ui.rememberViewModelScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CancellationException
import slothstream.tv.data.ServerApi
import slothstream.tv.detail.DetailRoute
import slothstream.tv.detail.DetailViewModel
import slothstream.tv.home.HomeRoute
import slothstream.tv.home.HomeViewModel
import slothstream.tv.input.GamepadNavigation
import slothstream.tv.input.GamepadReader
import slothstream.tv.input.PadButton
import slothstream.tv.input.RightClickBack
import slothstream.tv.input.ScreenShortcuts
import slothstream.tv.games.GamesRoute
import slothstream.tv.ui.LocalPalette
import slothstream.tv.ui.animatePalette
import slothstream.tv.ui.ThemeStore
import slothstream.tv.nav.SIDE_MENU_WIDTH
import slothstream.tv.nav.MENU_SECTIONS
import slothstream.tv.nav.SideMenu
import slothstream.tv.nav.AppNavHost
import slothstream.tv.nav.Navigator
import slothstream.tv.nav.Screen
import slothstream.tv.pairing.BackgroundPairing
import slothstream.tv.pairing.PairingRoute
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import slothstream.tv.player.MpvRemote
import slothstream.tv.player.TrackPreferences
import slothstream.tv.search.RecentSearches
import slothstream.tv.search.RemoteQueryListener
import slothstream.tv.search.SearchRoute
import slothstream.tv.search.SearchViewModel
import slothstream.tv.settings.ForgetControllerRoute
import slothstream.tv.settings.SettingsRoute
import slothstream.tv.sources.SourcesRoute

fun main() {
    val gamepad = GamepadReader()
    val player = MpvRemote()
    val themeStore = ThemeStore()
    val launcher = AppLauncher(
        gamepad = gamepad,
        player = player,
        palette = { themeStore.palette.value },
    )
    val api = ServerApi()

    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "SlothStream",
            state = rememberWindowState(placement = WindowPlacement.Fullscreen),
            undecorated = true,
        ) {
            App(
                api = api,
                gamepad = gamepad,
                player = player,
                launcher = launcher,
                themeStore = themeStore,
            )
        }
    }
}

@Composable
private fun App(
    api: ServerApi,
    gamepad: GamepadReader,
    player: MpvRemote,
    launcher: AppLauncher,
    themeStore: ThemeStore,
) {
    val scope = rememberViewModelScope()
    val screenStates = rememberSaveableStateHolder()
    val navigator = remember { Navigator(screenStates) }
    val shortcuts = remember { ScreenShortcuts() }
    val trackPreferences = remember { TrackPreferences() }
    // Home and Search keep their state (rows, query) for the life of the app.
    val homeViewModel = remember {
        HomeViewModel(
            api = api,
            scope = scope,
        )
    }
    val searchViewModel = remember {
        SearchViewModel(
            api = api,
            scope = scope,
            recentSearches = RecentSearches(),
        )
    }

    // The side menu, beside every section. It never takes focus: while open it takes the pad's presses, and focus
    // waits on the item the viewer left. Back opens it from a section; from the open menu, Back goes Home.
    var menuOpen by remember { mutableStateOf(false) }
    var menuHighlight by remember { mutableStateOf<Screen>(Screen.Home) }
    val openMenu: () -> Unit = {
        menuHighlight = navigator.current
        menuOpen = true
    }
    val openSection: (Screen) -> Unit = { target ->
        menuOpen = false
        if (target != navigator.current) navigator.switchTo(target)
    }
    val onBack: () -> Unit = {
        when {
            menuOpen && navigator.current != Screen.Home -> openSection(Screen.Home)
            menuOpen -> menuOpen = false
            navigator.current.isSection -> openMenu()
            else -> navigator.goBack()
        }
    }
    val onMenuPress: (PadButton) -> Boolean = press@{ button ->
        if (!menuOpen) return@press false
        val index = MENU_SECTIONS.indexOf(menuHighlight)
        when (button) {
            PadButton.UP -> menuHighlight = MENU_SECTIONS[(index - 1).coerceAtLeast(0)]
            PadButton.DOWN -> menuHighlight = MENU_SECTIONS[(index + 1).coerceAtMost(MENU_SECTIONS.lastIndex)]
            PadButton.CONFIRM, PadButton.CONFIRM_HELD -> openSection(menuHighlight)
            PadButton.RIGHT -> menuOpen = false
            PadButton.BACK -> return@press false // onBack handles it
            else -> Unit
        }
        true
    }

    RightClickBack(onBack = onBack)
    RemoteQueryListener(api = api) { text ->
        searchViewModel.onRemoteQuery(text)
        if (navigator.current != Screen.Search) navigator.goTo(Screen.Search)
    }
    GamepadNavigation(
        reader = gamepad,
        player = player,
        onBack = onBack,
        onLeftEdge = { if (navigator.current.isSection) openMenu() },
        interceptPress = onMenuPress,
        onShortcut = shortcuts::handle,
    )
    // A fresh install has no keys yet; start on Settings so the form's address is on screen.
    LaunchedEffect(Unit) {
        if (!api.isConfiguredOrUnreachable()) navigator.goTo(Screen.Settings)
    }
    // Pairing (opened from Settings) closes by itself once a controller connects.
    val padConnected by gamepad.connected.collectAsStateWithLifecycle()
    LaunchedEffect(padConnected) {
        if (padConnected && navigator.current == Screen.Pairing) navigator.goBack()
    }
    // With no controller, one in pairing mode pairs from any screen; the Pairing screen runs its own scan.
    val scanning = !padConnected && navigator.current != Screen.Pairing

    val chosenPalette by themeStore.palette.collectAsStateWithLifecycle()
    val palette = animatePalette(chosenPalette)

    TvDensity {
        CompositionLocalProvider(LocalPalette provides palette) {
            // The ground shows beside sections, where the menu sits closed.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.background),
            ) {
                val section = navigator.current.isSection
                val contentInset by animateDpAsState(
                    targetValue = if (section) SIDE_MENU_WIDTH else 0.dp,
                    label = "menu inset",
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = contentInset),
                ) {
                    AppNavHost(
                        navigator = navigator,
                        screenStates = screenStates,
                    ) { screen ->
                        when (screen) {
                            Screen.Games -> GamesRoute(launcher = launcher)
                            Screen.Home -> HomeRoute(
                                viewModel = homeViewModel,
                                api = api,
                                navigator = navigator,
                                shortcuts = shortcuts,
                            )
                            Screen.Search -> SearchRoute(
                                viewModel = searchViewModel,
                                api = api,
                                navigator = navigator,
                                shortcuts = shortcuts,
                            )
                            is Screen.Detail -> DetailRoute(
                                screen = screen,
                                viewModel = navigator.detailViewModel(screen) {
                                    DetailViewModel(
                                        title = screen.title,
                                        api = api,
                                        scope = scope,
                                        preloaded = homeViewModel.cachedDetail(screen.title),
                                        autoplay = screen.autoplay,
                                    )
                                },
                                api = api,
                                launcher = launcher,
                                trackPreferences = trackPreferences,
                                navigator = navigator,
                                shortcuts = shortcuts,
                            )
                            Screen.Settings -> SettingsRoute(
                                api = api,
                                themeStore = themeStore,
                                navigator = navigator,
                            )
                            Screen.Pairing -> PairingRoute()
                            is Screen.ForgetController -> ForgetControllerRoute(
                                screen = screen,
                                navigator = navigator,
                            )
                            is Screen.Sources -> SourcesRoute(
                                screen = screen,
                                api = api,
                                navigator = navigator,
                            )
                        }
                    }
                }
                if (section) {
                    SideMenu(
                        current = navigator.current,
                        open = menuOpen,
                        highlighted = menuHighlight,
                        onSectionClicked = openSection,
                    )
                }
                if (scanning) {
                    BackgroundPairing(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(32.dp),
                    )
                }
            }
        }
    }
}

/** A server that cannot be reached counts as configured: Home then shows the error and Retry. */
private suspend fun ServerApi.isConfiguredOrUnreachable(): Boolean = try {
    isConfigured()
} catch (exception: CancellationException) {
    throw exception
} catch (_: Exception) {
    true
}
