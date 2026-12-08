package slothstream.tv.pairing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import slothstream.tv.ui.rememberViewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun PairingRoute() {
    val scope = rememberViewModelScope() // scanning stops when the screen closes
    val viewModel = remember {
        PairingViewModel(
            bluetooth = Bluetoothctl(),
            scope = scope,
        )
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    PairingScreen(state)
}
