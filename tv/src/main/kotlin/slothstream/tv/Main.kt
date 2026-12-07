package slothstream.tv

import androidx.compose.desktop.ui.tooling.preview.Preview
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.launch
import slothstream.tv.input.GamepadNavigation
import slothstream.tv.input.GamepadReader

fun main() {
    val gamepad = GamepadReader()
    val launcher = AppLauncher(gamepad)
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "SlothStream",
            state = rememberWindowState(placement = WindowPlacement.Fullscreen),
            undecorated = true,
        ) {
            val scope = rememberCoroutineScope()
            GamepadNavigation(
                reader = gamepad,
                onBack = {},
            )
            HomeScreen(onMoonlightClicked = { scope.launch { launcher.launchMoonlight() } })
        }
    }
}

@Composable
fun HomeScreen(onMoonlightClicked: () -> Unit) {
    val firstItem = remember { FocusRequester() }
    LaunchedEffect(Unit) { firstItem.requestFocus() }
    MaterialTheme(colorScheme = darkColorScheme()) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(
                verticalArrangement = Arrangement.spacedBy(
                    space = 48.dp,
                    alignment = Alignment.CenterVertically,
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "SlothStream",
                    style = MaterialTheme.typography.displayLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    TvButton(
                        modifier = Modifier.focusRequester(firstItem),
                        text = "Moonlight",
                        onClick = onMoonlightClicked,
                    )
                    TvButton(
                        text = "Settings",
                        onClick = {},
                    )
                }
            }
        }
    }
}

/** A button that shows a clear focus ring, since a 10-foot UI is driven by focus, not a pointer. */
@Composable
private fun TvButton(
    modifier: Modifier = Modifier,
    text: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    OutlinedButton(
        modifier = modifier,
        onClick = onClick,
        interactionSource = interactionSource,
        border = BorderStroke(
            width = if (focused) 4.dp else 1.dp,
            color = if (focused) Color.White else Color.Gray,
        ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.headlineMedium,
        )
    }
}

@Preview
@Composable
private fun HomeScreenPreview() {
    HomeScreen(onMoonlightClicked = {})
}
