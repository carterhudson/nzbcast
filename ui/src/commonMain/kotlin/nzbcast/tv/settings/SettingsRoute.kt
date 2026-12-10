package nzbcast.tv.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import nzbcast.tv.ui.rememberViewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nzbcast.tv.data.ServerApi
import nzbcast.tv.nav.Navigator
import nzbcast.tv.nav.Screen
import nzbcast.tv.ui.ThemeStore

@Composable
fun SettingsRoute(
    api: ServerApi,
    themeStore: ThemeStore,
    audioOutput: AudioOutputControl?,
    controllerList: ControllerList?,
    navigator: Navigator,
) {
    val scope = rememberViewModelScope()
    val viewModel = remember {
        SettingsViewModel(
            settingsUrl = api.settingsUrl,
            audioOutput = audioOutput,
            controllerList = controllerList,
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
        logsPage = { modifier ->
            LogsRoute(
                modifier = modifier,
                api = api,
            )
        },
    )
}
