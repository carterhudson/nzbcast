package slothstream.tv.pairing

import androidx.compose.desktop.ui.tooling.preview.Preview
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun PairingScreen(state: PairingUiState) {
    MaterialTheme(colorScheme = darkColorScheme()) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(
                verticalArrangement = Arrangement.spacedBy(
                    space = 24.dp,
                    alignment = Alignment.CenterVertically,
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Pair a controller",
                    style = MaterialTheme.typography.displaySmall,
                )
                Text(
                    text = when (state) {
                        PairingUiState.Searching -> "Hold PS and Create until the light flashes"
                        is PairingUiState.Pairing -> "Pairing ${state.name}…"
                        is PairingUiState.Paired -> "${state.name} paired"
                        is PairingUiState.Failed -> "Could not pair ${state.name}. Trying again…"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.LightGray,
                )
            }
        }
    }
}

@Preview
@Composable
private fun PairingScreenPreview() {
    PairingScreen(PairingUiState.Pairing("DualSense Wireless Controller"))
}
