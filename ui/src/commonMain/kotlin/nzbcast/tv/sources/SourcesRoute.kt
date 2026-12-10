package nzbcast.tv.sources

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import nzbcast.tv.ui.rememberViewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nzbcast.tv.data.ServerApi
import nzbcast.tv.nav.Navigator
import nzbcast.tv.nav.Screen

/** A picked source goes back to the detail page, which plays it. */
@Composable
fun SourcesRoute(
    screen: Screen.Sources,
    api: ServerApi,
    navigator: Navigator,
) {
    val scope = rememberViewModelScope()
    val viewModel = remember(screen) {
        SourcesViewModel(
            target = screen.target,
            api = api,
            scope = scope,
        )
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    SourcesScreen(
        label = screen.label,
        note = screen.note,
        state = state,
        onSourceClicked = { source ->
            navigator.goBack()
            navigator
                .existingDetailViewModel(Screen.Detail(screen.title))
                ?.onSourcePicked(
                    target = screen.target,
                    sourceId = source.id,
                )
        },
        onRetryClicked = viewModel::onRetryClicked,
    )
}
