package nzbcast.web

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import io.ktor.client.engine.js.Js
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.merge
import nzbcast.tv.App
import nzbcast.tv.data.ServerApi
import nzbcast.tv.input.withGestures
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import nzbcast.tv.nav.BackArrow
import nzbcast.tv.nav.MENU_SECTIONS
import nzbcast.tv.nav.Screen
import nzbcast.tv.player.TrackPreferences
import nzbcast.tv.search.RecentSearches
import nzbcast.tv.ui.ThemeStore

/** The browser app: the TV's screens, talking to the server that served this page. Games and Pairing stay on the TV. */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val api = ServerApi(
        baseUrl = window.location.origin,
        engine = Js,
    )
    val player = BrowserVideoPlayer(api)
    // While a video is open, presses go to it instead.
    val presses = merge(keyboardButtonEvents(), gamepadButtonEvents(), mouseButtonEvents())
        .withGestures()
        .filter { !player.handle(it) }
    val themeStore = ThemeStore(LocalStorageStore("nzbcast.theme."))
    val trackPreferences = TrackPreferences(LocalStorageStore("nzbcast.tracks."))
    val recentSearches = RecentSearches(LocalStorageStore("nzbcast.search."))

    ComposeViewport(checkNotNull(document.body) { "The page has no body" }) {
        App(
            api = api,
            themeStore = themeStore,
            player = player,
            trackPreferences = trackPreferences,
            recentSearches = recentSearches,
            presses = presses,
            pressConfirm = ::pressEnter,
            onFocusMoved = {},
            audioOutput = null,
            controllerList = null,
            menuSections = MENU_SECTIONS - Screen.Games,
            deviceScreen = { _, _ -> },
            // The sections have the side menu; every other screen gets an arrow for going back with a mouse.
            deviceOverlay = { navigator ->
                if (navigator.current !in MENU_SECTIONS) {
                    BackArrow(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp),
                        onClick = navigator::goBack,
                    )
                }
            },
        )
    }
}
