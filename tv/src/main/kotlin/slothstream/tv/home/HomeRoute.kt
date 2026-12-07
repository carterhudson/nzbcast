package slothstream.tv.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import slothstream.tv.data.ServerApi
import slothstream.tv.input.PadButton
import slothstream.tv.input.ScreenShortcut
import slothstream.tv.input.ScreenShortcuts
import slothstream.tv.nav.Navigator
import slothstream.tv.nav.Screen

@Composable
fun HomeRoute(
    viewModel: HomeViewModel,
    api: ServerApi,
    navigator: Navigator,
    shortcuts: ScreenShortcuts,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Continue watching and My List change on other screens; refresh whenever Home shows.
    LaunchedEffect(Unit) { viewModel.onShown() }
    // Held Triangle (or Delete) removes the focused title from Continue watching.
    ScreenShortcut(shortcuts) { button ->
        (button == PadButton.NORTH_HELD).also { held ->
            if (held) viewModel.onRemoveFromContinueWatchingPressed()
        }
    }

    HomeScreen(
        state = state,
        loadImage = api::image,
        onSearchClicked = { navigator.goTo(Screen.Search) },
        onSettingsClicked = { navigator.goTo(Screen.Settings) },
        onRetryClicked = viewModel::onRetryClicked,
        onTitleClicked = { navigator.goTo(Screen.Detail(it)) },
        onTitleFocusChanged = viewModel::onTitleFocusChanged,
    )
}
