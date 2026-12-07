package slothstream.tv.settings

import androidx.compose.desktop.ui.tooling.preview.Preview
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
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import slothstream.tv.home.TvButton
import slothstream.tv.ui.QrCode
import slothstream.tv.ui.SCREEN_MARGIN

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onAudioClicked: (AudioChoice) -> Unit,
    onPairControllerClicked: () -> Unit,
) {
    val firstButton = remember { FocusRequester() }
    LaunchedEffect(Unit) { firstButton.requestFocus() }
    MaterialTheme(colorScheme = darkColorScheme()) {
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
                Section("Controllers") {
                    TvButton(
                        text = "Pair a controller",
                        onClick = onPairControllerClicked,
                    )
                }
            }
        }
    }
}

@Composable
private fun Section(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = Color.LightGray,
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
        ),
        onAudioClicked = {},
        onPairControllerClicked = {},
    )
}
