package nzbcast.tv.settings

import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.background
import nzbcast.tv.ui.AppColors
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
import nzbcast.tv.ui.AppTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import nzbcast.tv.ui.TvButton
import nzbcast.tv.ui.LocalQrCode
import nzbcast.tv.ui.SCREEN_MARGIN
import nzbcast.tv.pairing.BluetoothDevice
import nzbcast.tv.ui.Palette

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onAudioClicked: (AudioChoice) -> Unit,
    onThemeClicked: (Palette) -> Unit,
    onControllerClicked: (BluetoothDevice) -> Unit,
    onPairControllerClicked: () -> Unit,
    /** The Logs page, which follows the server's log while shown; it fills the [Modifier]'s height. */
    logsPage: @Composable (Modifier) -> Unit,
) {
    // Screen-local: Controllers comes first, so returning from pairing or forgetting lands back on its page.
    var selected by remember { mutableStateOf(state.categories.first()) }
    val firstCategory = remember { FocusRequester() }
    LaunchedEffect(Unit) { firstCategory.requestFocus() }
    AppTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Focusing a category shows its page; Right moves into the page, Left comes back.
                Column(
                    modifier = Modifier
                        .width(300.dp)
                        .fillMaxHeight()
                        .background(AppColors.Raised)
                        .padding(
                            horizontal = 24.dp,
                            vertical = 48.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        modifier = Modifier.padding(
                            start = 12.dp,
                            bottom = 16.dp,
                        ),
                        text = "Settings",
                        style = MaterialTheme.typography.headlineLarge,
                    )
                    state.categories.forEachIndexed { index, category ->
                        TvButton(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (index == 0) Modifier.focusRequester(firstCategory) else Modifier)
                                .onFocusChanged { if (it.isFocused) selected = category },
                            text = category.label,
                            quiet = category != selected,
                            onClick = { selected = category },
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        // Logs scrolls inside its own list, which fills the page.
                        .then(
                            if (selected == SettingsCategory.LOGS) {
                                Modifier
                            } else {
                                Modifier.verticalScroll(rememberScrollState())
                            },
                        )
                        .padding(
                            horizontal = SCREEN_MARGIN,
                            vertical = 48.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = selected.title,
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        modifier = Modifier.padding(bottom = 20.dp),
                        text = selected.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = AppColors.Muted,
                    )
                    when (selected) {
                        SettingsCategory.CONTROLLERS -> ControllersPage(
                            controllers = state.controllers,
                            onControllerClicked = onControllerClicked,
                            onPairControllerClicked = onPairControllerClicked,
                        )
                        SettingsCategory.AUDIO -> Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            AudioChoice.entries.forEach { choice ->
                                TvButton(
                                    text = if (choice == state.audio) "✓ ${choice.label}" else choice.label,
                                    onClick = { onAudioClicked(choice) },
                                )
                            }
                        }
                        SettingsCategory.APPEARANCE -> Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                            Palette.all.chunked(2).forEach { pair ->
                                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                                    pair.forEach { theme ->
                                        ThemeCard(
                                            theme = theme,
                                            selected = theme == state.theme,
                                            onClick = { onThemeClicked(theme) },
                                        )
                                    }
                                }
                            }
                        }
                        SettingsCategory.LOGS -> logsPage(Modifier.weight(1f))
                        SettingsCategory.SERVER -> Row(
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val qrCode = LocalQrCode.current
                            qrCode?.invoke(Modifier.size(160.dp), state.settingsUrl)
                            Text(
                                text = if (qrCode == null) {
                                    "Open ${state.settingsUrl}"
                                } else {
                                    "Scan with a phone, or open\n${state.settingsUrl}"
                                },
                                style = MaterialTheme.typography.headlineSmall,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ControllersPage(
    controllers: List<BluetoothDevice>,
    onControllerClicked: (BluetoothDevice) -> Unit,
    onPairControllerClicked: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (controllers.isEmpty()) {
            Text(
                text = "No controllers paired",
                style = MaterialTheme.typography.bodyLarge,
                color = AppColors.Muted,
            )
        }
        controllers.forEach { controller ->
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

private fun BluetoothDevice.settingsLabel(): String = "$name · ${if (connected) "Connected" else "Not connected"}"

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
        logsPage = {},
    )
}
