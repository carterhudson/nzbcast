package slothstream.tv

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.compose.desktop.ui.tooling.preview.Preview
import androidx.compose.ui.window.Window

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "SlothStream",
        state = rememberWindowState(placement = WindowPlacement.Fullscreen),
        undecorated = true,
    ) {
        HomeScreen()
    }
}

@Composable
fun HomeScreen() {
    MaterialTheme(colorScheme = darkColorScheme()) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "SlothStream",
                    style = MaterialTheme.typography.displayLarge,
                )
            }
        }
    }
}

@Preview
@Composable
private fun HomeScreenPreview() {
    HomeScreen()
}
