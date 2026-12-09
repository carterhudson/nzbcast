package slothstream.tv.games

import androidx.compose.foundation.Image
import slothstream.tv.ui.focusGrow
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import slothstream.tv.moonlight.GameApp
import slothstream.tv.ui.LoadingIndicator
import slothstream.tv.ui.SlothColors
import slothstream.tv.ui.SlothTheme
import slothstream.tv.ui.TvButton
import slothstream.tv.ui.focusRing
import slothstream.tv.ui.rememberImage

private val TileShape = RoundedCornerShape(10.dp)

/** The paired PC's apps as box-art tiles; or why there are none, with a way to fix it. */
@Composable
fun GamesScreen(
    state: GamesUiState,
    loadBoxArt: suspend (String) -> ImageBitmap?,
    onGameClicked: (GameApp) -> Unit,
    onQuitSessionClicked: () -> Unit,
    onRetryClicked: () -> Unit,
    onOpenMoonlightClicked: () -> Unit,
) {
    SlothTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = SlothColors.Background,
        ) {
            when (state) {
                GamesUiState.Loading -> Box(contentAlignment = Alignment.Center) { LoadingIndicator() }
                is GamesUiState.Ready -> GameGrid(
                    state = state,
                    loadBoxArt = loadBoxArt,
                    onGameClicked = onGameClicked,
                    onQuitSessionClicked = onQuitSessionClicked,
                )
                GamesUiState.NoHost -> Message(
                    title = "No gaming PC paired",
                    detail = "Pair one in Moonlight; its games then show here.",
                    onRetryClicked = null,
                    onOpenMoonlightClicked = onOpenMoonlightClicked,
                )
                is GamesUiState.Offline -> Message(
                    title = "${state.host} is not answering",
                    detail = "Wake the PC and check that Sunshine is running.",
                    onRetryClicked = onRetryClicked,
                    onOpenMoonlightClicked = onOpenMoonlightClicked,
                )
            }
        }
    }
}

@Composable
private fun GameGrid(
    state: GamesUiState.Ready,
    loadBoxArt: suspend (String) -> ImageBitmap?,
    onGameClicked: (GameApp) -> Unit,
    onQuitSessionClicked: () -> Unit,
) {
    val apps = state.apps
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (apps.isNotEmpty()) first.requestFocus() }

    LazyVerticalGrid(
        modifier = Modifier.fillMaxSize(),
        columns = GridCells.Adaptive(minSize = 180.dp),
        contentPadding = PaddingValues(48.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        val running = state.running
        if (running != null) {
            item(
                key = "running",
                span = { GridItemSpan(maxLineSpan) },
            ) {
                RunningSession(
                    app = running,
                    quitting = state.quitting,
                    onResumeClicked = { onGameClicked(running) },
                    onQuitSessionClicked = onQuitSessionClicked,
                )
            }
        }
        itemsIndexed(
            items = apps,
            key = { _, app -> app.name },
        ) { index, app ->
            GameTile(
                modifier = if (index == 0) Modifier.focusRequester(first) else Modifier,
                app = app,
                loadBoxArt = loadBoxArt,
                onClick = { onGameClicked(app) },
            )
        }
    }
}

/** The app the PC is still running, with Moonlight's two choices for it. */
@Composable
private fun RunningSession(
    app: GameApp,
    quitting: Boolean,
    onResumeClicked: () -> Unit,
    onQuitSessionClicked: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (quitting) "Quitting ${app.name}..." else "${app.name} is running",
            style = MaterialTheme.typography.titleMedium,
        )
        TvButton(
            text = "Resume",
            primary = true,
            onClick = onResumeClicked,
        )
        TvButton(
            text = "Quit session",
            onClick = onQuitSessionClicked,
        )
    }
}

/** Box art, or the app's name until it loads; focused, it grows a little inside the ochre ring. */
@Composable
private fun GameTile(
    modifier: Modifier,
    app: GameApp,
    loadBoxArt: suspend (String) -> ImageBitmap?,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val art by rememberImage(
        url = app.boxArt?.path,
        loadImage = loadBoxArt,
    )

    Box(
        modifier = modifier
            .focusGrow(
                focused = focused,
                scale = 1.06f,
            )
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
                    width = 180.dp,
                    height = 240.dp,
                )
                .clip(TileShape)
                .background(SlothColors.Raised),
            contentAlignment = Alignment.Center,
        ) {
            val image = art
            if (image != null) {
                Image(
                    modifier = Modifier.fillMaxSize(),
                    bitmap = image,
                    contentDescription = app.name,
                    contentScale = ContentScale.Crop,
                )
            } else {
                Text(
                    modifier = Modifier.padding(12.dp),
                    text = app.name,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun Message(
    title: String,
    detail: String,
    onRetryClicked: (() -> Unit)?,
    onOpenMoonlightClicked: () -> Unit,
) {
    val primary = remember { FocusRequester() }
    LaunchedEffect(Unit) { primary.requestFocus() }

    Box(contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyLarge,
                color = SlothColors.Muted,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if (onRetryClicked != null) {
                    TvButton(
                        modifier = Modifier.focusRequester(primary),
                        text = "Retry",
                        onClick = onRetryClicked,
                    )
                }
                TvButton(
                    modifier = if (onRetryClicked == null) Modifier.focusRequester(primary) else Modifier,
                    text = "Open Moonlight",
                    quiet = onRetryClicked != null,
                    onClick = onOpenMoonlightClicked,
                )
            }
        }
    }
}

@Preview
@Composable
private fun GamesScreenPreview() {
    GamesScreen(
        state = previewApps().let { GamesUiState.Ready(apps = it, running = it[1]) },
        loadBoxArt = { null },
        onGameClicked = {},
        onQuitSessionClicked = {},
        onRetryClicked = {},
        onOpenMoonlightClicked = {},
    )
}

@Preview
@Composable
private fun GamesScreenOfflinePreview() {
    GamesScreen(
        state = GamesUiState.Offline(host = "DESKTOP-5U83FLN"),
        loadBoxArt = { null },
        onGameClicked = {},
        onQuitSessionClicked = {},
        onRetryClicked = {},
        onOpenMoonlightClicked = {},
    )
}

private fun previewApps(): List<GameApp> =
    listOf("Blue Prince", "DREDGE", "Slay the Spire 2", "Steam Big Picture").mapIndexed { index, name ->
        GameApp(host = "DESKTOP", id = index + 1, name = name, boxArt = null)
    }
