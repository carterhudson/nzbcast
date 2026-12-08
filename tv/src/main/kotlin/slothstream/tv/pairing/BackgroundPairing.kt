package slothstream.tv.pairing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import slothstream.tv.ui.rememberViewModelScope

/** Scans for a controller while in composition, with the indicator showing it; leaving composition stops the scan. */
@Composable
fun BackgroundPairing(modifier: Modifier = Modifier) {
    val scope = rememberViewModelScope()
    val viewModel = remember {
        BackgroundPairingViewModel(
            bluetooth = Bluetoothctl(),
            scope = scope,
        )
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    state?.let { scanning ->
        PairingIndicator(
            modifier = modifier,
            state = scanning,
        )
    }
}
