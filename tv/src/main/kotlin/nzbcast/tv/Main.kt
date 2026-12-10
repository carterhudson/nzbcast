package nzbcast.tv

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.ktor.client.engine.cio.CIO
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.withContext
import nzbcast.tv.data.PreferencesStore
import nzbcast.tv.data.PropertiesFileStore
import nzbcast.tv.data.ServerApi
import nzbcast.tv.data.lanBaseUrl
import nzbcast.tv.games.GamesRoute
import nzbcast.tv.input.GamepadReader
import nzbcast.tv.input.NavigationSound
import nzbcast.tv.input.pressAwtEnter
import nzbcast.tv.nav.MENU_SECTIONS
import nzbcast.tv.nav.Screen
import nzbcast.tv.pairing.BackgroundPairing
import nzbcast.tv.pairing.Bluetoothctl
import nzbcast.tv.pairing.PairingRoute
import nzbcast.tv.player.MpvRemote
import nzbcast.tv.player.TrackPreferences
import nzbcast.tv.search.RecentSearches
import nzbcast.tv.settings.AudioOutput
import nzbcast.tv.settings.ForgetControllerRoute
import nzbcast.tv.ui.LocalQrCode
import nzbcast.tv.ui.QrCode
import nzbcast.tv.ui.ThemeStore
import java.io.File
import java.util.prefs.Preferences

fun main() {
    val gamepad = GamepadReader()
    val player = MpvRemote()
    val themeStore = ThemeStore(
        PropertiesFileStore(File(System.getProperty("user.home"), ".config/nzbcast/tv.properties")),
    )
    val launcher = AppLauncher(
        gamepad = gamepad,
        player = player,
        palette = { themeStore.palette.value },
    )
    val serverUrl = System.getenv("NZBCAST_SERVER") ?: "http://localhost:8700"
    val api = ServerApi(
        baseUrl = serverUrl,
        engine = CIO,
        phoneBaseUrl = lanBaseUrl(serverUrl),
    )
    // While mpv plays, presses go to it instead.
    val presses = gamepad.presses().filter { !player.handle(it) }

    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "NzbCast",
            state = rememberWindowState(placement = WindowPlacement.Fullscreen),
            undecorated = true,
        ) {
            LaunchedEffect(Unit) { withContext(Dispatchers.IO) { NavigationSound.warmUp() } }
            CompositionLocalProvider(
                LocalQrCode provides { modifier, text ->
                    QrCode(
                        modifier = modifier,
                        text = text,
                    )
                },
            ) {
                App(
                    api = api,
                    themeStore = themeStore,
                    player = launcher,
                    trackPreferences = remember {
                        TrackPreferences(PreferencesStore(Preferences.userRoot().node("nzbcast/tracks")))
                    },
                    recentSearches = remember {
                        RecentSearches(PreferencesStore(Preferences.userRoot().node("nzbcast/search")))
                    },
                    presses = presses,
                    pressConfirm = ::pressAwtEnter,
                    onFocusMoved = NavigationSound::tick,
                    audioOutput = remember { AudioOutput() },
                    controllerList = remember { Bluetoothctl() },
                    menuSections = MENU_SECTIONS,
                    deviceScreen = { screen, navigator ->
                        when (screen) {
                            Screen.Games -> GamesRoute(launcher = launcher)
                            Screen.Pairing -> PairingRoute()
                            is Screen.ForgetController -> ForgetControllerRoute(
                                screen = screen,
                                navigator = navigator,
                            )
                            else -> Unit
                        }
                    },
                    deviceOverlay = { navigator ->
                        // Pairing (opened from Settings) closes by itself once a controller connects.
                        val padConnected by gamepad.connected.collectAsStateWithLifecycle()
                        LaunchedEffect(padConnected) {
                            if (padConnected && navigator.current == Screen.Pairing) navigator.goBack()
                        }
                        // With no controller, one in pairing mode pairs from any screen; Pairing runs its own scan.
                        if (!padConnected && navigator.current != Screen.Pairing) {
                            BackgroundPairing(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(32.dp),
                            )
                        }
                    },
                )
            }
        }
    }
}
