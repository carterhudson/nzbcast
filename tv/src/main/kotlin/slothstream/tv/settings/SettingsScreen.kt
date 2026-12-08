package slothstream.tv.settings

import slothstream.tv.ui.SlothColors
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import slothstream.tv.ui.SlothTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import slothstream.tv.ui.TvButton
import slothstream.tv.ui.QrCode
import slothstream.tv.ui.SCREEN_MARGIN
import slothstream.tv.pairing.BluetoothDevice
import slothstream.tv.ui.Palette

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onAudioClicked: (AudioChoice) -> Unit,
    onThemeClicked: (Palette) -> Unit,
    onControllerClicked: (BluetoothDevice) -> Unit,
    onPairControllerClicked: () -> Unit,
) {
    val firstButton = remember { FocusRequester() }
    LaunchedEffect(Unit) { firstButton.requestFocus() }
    SlothTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            // Scrolls, so sections below the fold get their full height and come into view as focus moves there.
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(
                        horizontal = SCREEN_MARGIN,
                        vertical = 27.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(32.dp),
            ) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineLarge,
                )
                Section("Server") {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        QrCode(
                            modifier = Modifier.size(160.dp),
                            text = state.settingsUrl,
                        )
                        Text(
                            text = "Scan with a phone, or open\n${state.settingsUrl}",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                    }
                }
                Section("Audio output") {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        AudioChoice.entries.forEachIndexed { index, choice ->
                            TvButton(
                                modifier = if (index == 0) Modifier.focusRequester(firstButton) else Modifier,
                                text = if (choice == state.audio) "✓ ${choice.label}" else choice.label,
                                onClick = { onAudioClicked(choice) },
                            )
                        }
                    }
                }
                Section("Theme") {
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        Palette.all.forEach { theme ->
                            ThemeCard(
                                theme = theme,
                                selected = theme == state.theme,
                                onClick = { onThemeClicked(theme) },
                            )
                        }
                    }
                }
                Section("Controllers") {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (state.controllers.isEmpty()) {
                            Text(
                                text = "No controllers paired",
                                style = MaterialTheme.typography.bodyLarge,
                                color = SlothColors.Muted,
                            )
                        }
                        state.controllers.forEach { controller ->
                            TvButton(
                                text = controller.settingsLabel(),
                                onClick = { onControllerClicked(controller) },
                            )
                        }
                        TvButton(
                            text = "Pair a controller",
                            onClick = onPairControllerClicked,
                        )
                    }
                }
            }
        }
    }
}

private fun BluetoothDevice.settingsLabel(): String = "$name · ${if (connected) "Connected" else "Not connected"}"

@Composable
private fun Section(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = SlothColors.Muted,
        )
        content()
    }
}

@Preview
@Composable
private fun SettingsScreenPreview() {
    SettingsScreen(
        state = SettingsUiState(
            settingsUrl = "http://192.168.4.141:8700/settings",
            audio = AudioChoice.SURROUND_51,
            controllers = listOf(
                BluetoothDevice(
                    address = "A0:5A:5C:00:00:01",
                    name = "DualSense Wireless Controller",
                    connected = true,
                ),
                BluetoothDevice(
                    address = "A0:5A:5C:00:00:02",
                    name = "Xbox Wireless Controller",
                ),
            ),
        ),
        onAudioClicked = {},
        onThemeClicked = {},
        onControllerClicked = {},
        onPairControllerClicked = {},
    )
}
