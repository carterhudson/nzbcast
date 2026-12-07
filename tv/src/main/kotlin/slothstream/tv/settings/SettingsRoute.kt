package slothstream.tv.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import slothstream.tv.data.ServerApi
import slothstream.tv.nav.Navigator
import slothstream.tv.nav.Screen

@Composable
fun SettingsRoute(
    api: ServerApi,
    navigator: Navigator,
) {
    val scope = rememberCoroutineScope()
    val viewModel = remember {
        SettingsViewModel(
            settingsUrl = api.settingsUrl,
            audioOutput = AudioOutput(),
            scope = scope,
        )
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    SettingsScreen(
        state = state,
        onAudioClicked = viewModel::onAudioClicked,
        onPairControllerClicked = { navigator.goTo(Screen.Pairing) },
    )
}
