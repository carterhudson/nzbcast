package slothstream.tv.launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import slothstream.tv.ui.SlothColors
import slothstream.tv.ui.SlothTheme
import slothstream.tv.ui.focusRing

private val TileShape = RoundedCornerShape(12.dp)

/** Two large tiles: Movies & TV opens the streaming app, Games lists what the gaming PC offers. */
@Composable
fun LauncherScreen(
    onMoviesClicked: () -> Unit,
    onGamesClicked: () -> Unit,
) {
    val moviesTile = remember { FocusRequester() }
    LaunchedEffect(Unit) { moviesTile.requestFocus() }

    SlothTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(
                    space = 32.dp,
                    alignment = Alignment.CenterHorizontally,
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LauncherTile(
                    modifier = Modifier.focusRequester(moviesTile),
                    title = "Movies & TV",
                    subtitle = "SlothStream",
                    onClick = onMoviesClicked,
                )
                LauncherTile(
                    title = "Games",
                    subtitle = "From your PC",
                    onClick = onGamesClicked,
                )
            }
        }
    }
}

@Composable
private fun LauncherTile(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    Box(
        modifier = modifier
            .scale(if (focused) 1.04f else 1f)
            .focusRing(focused)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .focusable(interactionSource = interactionSource),
    ) {
        Box(
            modifier = Modifier
                .size(
                    width = 260.dp,
                    height = 160.dp,
                )
                .clip(TileShape)
                .background(SlothColors.Understory),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = SlothColors.Lichen,
                )
            }
        }
    }
}

@Preview
@Composable
private fun LauncherScreenPreview() {
    LauncherScreen(
        onMoviesClicked = {},
        onGamesClicked = {},
    )
}
