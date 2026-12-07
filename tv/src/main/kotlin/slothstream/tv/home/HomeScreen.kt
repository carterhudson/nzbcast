package slothstream.tv.home

import androidx.compose.desktop.ui.tooling.preview.Preview
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.key
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import slothstream.tv.ui.TvRow
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.ExperimentalFoundationApi
import slothstream.shared.HomeRow
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import slothstream.shared.MediaType
import slothstream.shared.TitleSummary

private val PosterShape = RoundedCornerShape(8.dp)

@Composable
fun HomeScreen(
    state: HomeUiState,
    loadPoster: suspend (String) -> ImageBitmap?,
    onSearchClicked: () -> Unit,
    onMoonlightClicked: () -> Unit,
    onRetryClicked: () -> Unit,
    onTitleClicked: (TitleSummary) -> Unit,
    onTitleFocusChanged: (String, TitleSummary, Boolean) -> Unit,
) {
    val searchButton = remember { FocusRequester() }
    // The poster focused when the user left; saved with the screen, so Back returns to it.
    var lastFocusedPoster by rememberSaveable { mutableStateOf<String?>(null) }
    // Focus lands on the last focused poster, else the first poster of the first row.
    val focusTarget = lastFocusedPoster ?: (state as? HomeUiState.Loaded)?.rows?.firstOrNull()?.let { row ->
        row.titles.firstOrNull()?.let { posterKey(row.label, it) }
    }
    val posterFocus = remember { FocusRequester() }
    val loaded = state is HomeUiState.Loaded
    LaunchedEffect(loaded) {
        // While rows load (or failed to), Search holds focus so the pad still works.
        if (loaded) withFrameNanos {} // the rows lay out their visible posters first
        if (!loaded || !posterFocus.requestFocus()) searchButton.requestFocus()
    }
    MaterialTheme(colorScheme = darkColorScheme()) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(
                // Android TV's overscan-safe margins.
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(
                        horizontal = 48.dp,
                        vertical = 27.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    Text(
                        modifier = Modifier.padding(end = 24.dp),
                        text = "SlothStream",
                        style = MaterialTheme.typography.headlineLarge,
                    )
                    TvButton(
                        modifier = Modifier.focusRequester(searchButton),
                        text = "Search",
                        onClick = onSearchClicked,
                    )
                    TvButton(
                        text = "Moonlight",
                        onClick = onMoonlightClicked,
                    )
                }
                when (state) {
                    HomeUiState.Loading -> Text(
                        text = "Loading…",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    is HomeUiState.Failed -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        TvButton(
                            text = "Retry",
                            onClick = onRetryClicked,
                        )
                    }
                    // Keyed by label, so a row appearing above (Continue watching) keeps focus where it is.
                    is HomeUiState.Loaded -> state.rows.forEach { row ->
                        key(row.label) {
                        TitleRow(
                            label = row.label,
                            titles = row.titles,
                            loadPoster = loadPoster,
                            onTitleClicked = onTitleClicked,
                            restoreKey = focusTarget,
                            restoreFocus = posterFocus,
                            onPosterFocused = { lastFocusedPoster = it },
                            onTitleFocusChanged = { title, isFocused -> onTitleFocusChanged(row.label, title, isFocused) },
                            hint = "Hold △ to remove".takeIf { row.label == HomeRow.CONTINUE_WATCHING },
                        )
                        }
                    }
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
fun TitleRow(
    label: String,
    titles: List<TitleSummary>,
    loadPoster: suspend (String) -> ImageBitmap?,
    onTitleClicked: (TitleSummary) -> Unit,
    restoreKey: String? = null,
    restoreFocus: FocusRequester? = null,
    onPosterFocused: (String) -> Unit = {},
    onTitleFocusChanged: (TitleSummary, Boolean) -> Unit = { _, _ -> },
    hint: String? = null,
) {
    // When focus enters the row, scroll the whole row (label, posters, captions) into view, not only the poster.
    val rowInView = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    Column(
        modifier = Modifier
            .bringIntoViewRequester(rowInView)
            .onFocusChanged { if (it.hasFocus) scope.launch { rowInView.bringIntoView() } },
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleLarge,
            )
            hint?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray,
                )
            }
        }
        TvRow(
            items = titles,
            key = { "${it.type}-${it.tmdbId}" },
        ) { title ->
            val posterKey = posterKey(label, title)
            PosterCard(
                modifier = Modifier
                    .then(if (posterKey == restoreKey && restoreFocus != null) Modifier.focusRequester(restoreFocus) else Modifier)
                    .onFocusChanged {
                        if (it.isFocused) onPosterFocused(posterKey)
                        onTitleFocusChanged(title, it.isFocused)
                    },
                title = title,
                loadPoster = loadPoster,
                onClick = { onTitleClicked(title) },
            )
        }
    }
}

@Composable
private fun PosterCard(
    modifier: Modifier,
    title: TitleSummary,
    loadPoster: suspend (String) -> ImageBitmap?,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val poster by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = title.posterUrl,
    ) {
        value = title.posterUrl?.let { loadPoster(it) }
    }
    Box(
        modifier = modifier
            .size(
                width = 140.dp,
                height = 210.dp,
            )
            .scale(if (focused) 1.08f else 1f)
            .clip(PosterShape)
            .border(
                border = BorderStroke(
                    width = if (focused) 3.dp else 0.dp,
                    color = Color.White,
                ),
                shape = PosterShape,
            )
            .background(Color.DarkGray)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .focusable(interactionSource = interactionSource),
        contentAlignment = Alignment.Center,
    ) {
        val image = poster
        if (image != null) {
            Image(
                modifier = Modifier.fillMaxSize(),
                bitmap = image,
                contentDescription = title.name,
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(
                modifier = Modifier.padding(12.dp),
                text = title.name,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** A button with a clear focus ring, since a 10-foot UI is driven by focus, not a pointer. */
@Composable
fun TvButton(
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
            width = if (focused) 3.dp else 1.dp,
            color = if (focused) Color.White else Color.Gray,
        ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Preview
@Composable
private fun HomeScreenPreview() {
    HomeScreen(
        state = HomeUiState.Loaded(
            listOf(
                HomeRow(
                    label = "Trending movies",
                    titles = List(6) { index ->
                        TitleSummary(
                            tmdbId = index,
                            type = MediaType.MOVIE,
                            name = "Title $index",
                            year = 2026,
                            posterUrl = null,
                        )
                    },
                ),
            ),
        ),
        loadPoster = { null },
        onSearchClicked = {},
        onMoonlightClicked = {},
        onRetryClicked = {},
        onTitleClicked = {},
        onTitleFocusChanged = { _, _, _ -> },
    )
}

/** Label included: the same title can sit in two rows. */
private fun posterKey(
    rowLabel: String,
    title: TitleSummary,
) = "$rowLabel|${title.type}-${title.tmdbId}"
