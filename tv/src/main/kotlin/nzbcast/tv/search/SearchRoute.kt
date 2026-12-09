package nzbcast.tv.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nzbcast.tv.data.ServerApi
import nzbcast.tv.input.PadButton
import nzbcast.tv.input.ScreenShortcut
import nzbcast.tv.input.ScreenShortcuts
import nzbcast.tv.nav.Navigator
import nzbcast.tv.nav.Screen

@Composable
fun SearchRoute(
    viewModel: SearchViewModel,
    api: ServerApi,
    navigator: Navigator,
    shortcuts: ScreenShortcuts,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    ScreenShortcut(shortcuts) { button ->
        when (button) {
            PadButton.NORTH -> true.also { viewModel.onKeyClicked(' ') }
            // Square, or Backspace on a keyboard.
            PadButton.WEST, PadButton.NORTH_HELD -> true.also { viewModel.onDeleteClicked() }
            else -> false
        }
    }

    SearchScreen(
        state = state,
        remoteUrl = api.remoteUrl,
        loadPoster = api::image,
        onKeyClicked = viewModel::onKeyClicked,
        onSpaceClicked = { viewModel.onKeyClicked(' ') },
        onDeleteClicked = viewModel::onDeleteClicked,
        onClearClicked = viewModel::onClearClicked,
        onTitleClicked = {
            viewModel.onResultOpened()
            navigator.goTo(Screen.Detail(it))
        },
        onRecentClicked = viewModel::onRecentClicked,
    )
}
