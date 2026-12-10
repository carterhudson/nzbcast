package nzbcast.tv.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nzbcast.tv.data.ServerApi
import nzbcast.tv.ui.rememberViewModelScope

/** The Logs page of Settings. It follows the log only while shown. */
@Composable
fun LogsRoute(
    modifier: Modifier,
    api: ServerApi,
) {
    val scope = rememberViewModelScope()
    val viewModel = remember {
        LogsViewModel(
            api = api,
            scope = scope,
        )
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    LogsScreen(
        modifier = modifier,
        state = state,
        onClearClicked = viewModel::onClearClicked,
    )
}
