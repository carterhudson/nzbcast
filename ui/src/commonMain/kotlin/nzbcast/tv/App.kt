package nzbcast.tv

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import nzbcast.tv.data.ServerApi
import nzbcast.tv.detail.DetailRoute
import nzbcast.tv.detail.DetailViewModel
import nzbcast.tv.home.HomeRoute
import nzbcast.tv.home.HomeViewModel
import nzbcast.tv.input.GamepadNavigation
import nzbcast.tv.input.PadButton
import nzbcast.tv.input.ScreenShortcuts
import nzbcast.tv.nav.AppNavHost
import nzbcast.tv.nav.Navigator
import nzbcast.tv.nav.SIDE_MENU_WIDTH
import nzbcast.tv.nav.Screen
import nzbcast.tv.nav.SideMenu
import nzbcast.tv.player.TrackPreferences
import nzbcast.tv.player.VideoPlayer
import nzbcast.tv.search.RecentSearches
import nzbcast.tv.search.RemoteQueryListener
import nzbcast.tv.search.SearchRoute
import nzbcast.tv.search.SearchViewModel
import nzbcast.tv.settings.AudioOutputControl
import nzbcast.tv.settings.ControllerList
import nzbcast.tv.settings.SettingsRoute
import nzbcast.tv.sources.SourcesRoute
import nzbcast.tv.ui.LocalPalette
import nzbcast.tv.ui.ThemeStore
import nzbcast.tv.ui.animatePalette
import nzbcast.tv.ui.rememberViewModelScope

/**
 * The whole app: side menu, navigation and every screen, the same on the TV and in a browser. What differs per device
 * comes in as parameters; screens only one device has (the TV's Games and Pairing) are drawn by [deviceScreen].
 */
@Composable
fun App(
    api: ServerApi,
    themeStore: ThemeStore,
    player: VideoPlayer,
    trackPreferences: TrackPreferences,
    recentSearches: RecentSearches,
    /** The pad's presses, keyboard included. */
    presses: Flow<PadButton>,
    /** Clicks the focused item. */
    pressConfirm: () -> Unit,
    onFocusMoved: () -> Unit,
    audioOutput: AudioOutputControl?,
    controllerList: ControllerList?,
    /** The side menu's entries, in order. */
    menuSections: List<Screen>,
    deviceScreen: @Composable (screen: Screen, navigator: Navigator) -> Unit,
    /** Drawn over every screen, such as the TV's pairing indicator. */
    deviceOverlay: @Composable BoxScope.(navigator: Navigator) -> Unit = {},
) {
    val scope = rememberViewModelScope()
    val screenStates = rememberSaveableStateHolder()
    val navigator = remember { Navigator(screenStates) }
    val shortcuts = remember { ScreenShortcuts() }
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
            recentSearches = recentSearches,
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
        val index = menuSections.indexOf(menuHighlight)
        when (button) {
            PadButton.UP -> menuHighlight = menuSections[(index - 1).coerceAtLeast(0)]
            PadButton.DOWN -> menuHighlight = menuSections[(index + 1).coerceAtMost(menuSections.lastIndex)]
            PadButton.CONFIRM, PadButton.CONFIRM_HELD -> openSection(menuHighlight)
            PadButton.RIGHT -> menuOpen = false
            PadButton.BACK -> return@press false // onBack handles it
            else -> Unit
        }
        true
    }

    RemoteQueryListener(api = api) { text ->
        searchViewModel.onRemoteQuery(text)
        if (navigator.current != Screen.Search) navigator.goTo(Screen.Search)
    }
    GamepadNavigation(
        presses = presses,
        pressConfirm = pressConfirm,
        onFocusMoved = onFocusMoved,
        onBack = onBack,
        onLeftEdge = { if (navigator.current.isSection) openMenu() },
        interceptPress = onMenuPress,
        onShortcut = shortcuts::handle,
    )
    // A fresh install has no keys yet; start on Settings so the form's address is on screen.
    LaunchedEffect(Unit) {
        if (!api.isConfiguredOrUnreachable()) navigator.goTo(Screen.Settings)
    }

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
                                player = player,
                                trackPreferences = trackPreferences,
                                navigator = navigator,
                                shortcuts = shortcuts,
                            )
                            Screen.Settings -> SettingsRoute(
                                api = api,
                                themeStore = themeStore,
                                audioOutput = audioOutput,
                                controllerList = controllerList,
                                navigator = navigator,
                            )
                            is Screen.Sources -> SourcesRoute(
                                screen = screen,
                                api = api,
                                navigator = navigator,
                            )
                            Screen.Games, Screen.Pairing, is Screen.ForgetController -> deviceScreen(screen, navigator)
                        }
                    }
                }
                if (section) {
                    SideMenu(
                        sections = menuSections,
                        current = navigator.current,
                        open = menuOpen,
                        highlighted = menuHighlight,
                        onSectionClicked = openSection,
                    )
                }
                deviceOverlay(navigator)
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
