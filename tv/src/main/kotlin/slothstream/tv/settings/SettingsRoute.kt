package slothstream.tv.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import slothstream.tv.ui.rememberViewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import slothstream.tv.data.ServerApi
import slothstream.tv.nav.Navigator
import slothstream.tv.nav.Screen
import slothstream.tv.pairing.Bluetoothctl
import slothstream.tv.ui.ThemeStore

@Composable
fun SettingsRoute(
    api: ServerApi,
    themeStore: ThemeStore,
    navigator: Navigator,
) {
    val scope = rememberViewModelScope()
    val viewModel = remember {
        SettingsViewModel(
            settingsUrl = api.settingsUrl,
            audioOutput = AudioOutput(),
            bluetooth = Bluetoothctl(),
            themeStore = themeStore,
            scope = scope,
        )
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    SettingsScreen(
        state = state,
        onAudioClicked = viewModel::onAudioClicked,
        onThemeClicked = viewModel::onThemeClicked,
        onControllerClicked = { navigator.goTo(Screen.ForgetController(it)) },
        onPairControllerClicked = { navigator.goTo(Screen.Pairing) },
    )
}
