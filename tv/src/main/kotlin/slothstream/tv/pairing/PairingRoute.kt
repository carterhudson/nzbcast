package slothstream.tv.pairing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun PairingRoute() {
    val scope = rememberCoroutineScope() // scanning stops when the screen closes
    val viewModel = remember {
        PairingViewModel(
            bluetooth = Bluetoothctl(),
            scope = scope,
        )
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    PairingScreen(state)
}
