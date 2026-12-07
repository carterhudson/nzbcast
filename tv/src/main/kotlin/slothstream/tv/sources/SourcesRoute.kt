package slothstream.tv.sources

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import slothstream.tv.data.ServerApi
import slothstream.tv.nav.Navigator
import slothstream.tv.nav.Screen

/** A picked source goes back to the detail page, which plays it. */
@Composable
fun SourcesRoute(
    screen: Screen.Sources,
    api: ServerApi,
    navigator: Navigator,
) {
    val scope = rememberCoroutineScope()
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
