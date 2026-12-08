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

@Composable
fun SettingsRoute(
    api: ServerApi,
    navigator: Navigator,
) {
    val scope = rememberViewModelScope()
    val viewModel = remember {
        SettingsViewModel(
            settingsUrl = api.settingsUrl,
            audioOutput = AudioOutput(),
            bluetooth = Bluetoothctl(),
            scope = scope,
        )
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    SettingsScreen(
        state = state,
        onAudioClicked = viewModel::onAudioClicked,
        onControllerClicked = { navigator.goTo(Screen.ForgetController(it)) },
        onPairControllerClicked = { navigator.goTo(Screen.Pairing) },
    )
}
