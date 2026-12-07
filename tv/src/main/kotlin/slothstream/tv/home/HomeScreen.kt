package slothstream.tv.home

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.desktop.ui.tooling.preview.Preview
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import kotlin.math.roundToInt
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import slothstream.shared.HomeRow
import slothstream.shared.MediaType
import slothstream.shared.Ratings
import slothstream.shared.TitleDetail
import slothstream.shared.TitleSummary
import slothstream.tv.ui.SCREEN_MARGIN
import slothstream.tv.ui.SlothColors
import slothstream.tv.ui.SlothTheme
import slothstream.tv.ui.TitleFacts
import slothstream.tv.ui.TvButton
import slothstream.tv.ui.backdropKey
import slothstream.tv.ui.sharedBetweenScreens
import slothstream.tv.ui.titleKey

/** Room for the focused title's name, facts and two lines of synopsis, so the rows do not jump as focus moves. */
private val HERO_HEIGHT = 180.dp

@Composable
fun HomeScreen(
    state: HomeUiState,
    loadImage: suspend (String) -> ImageBitmap?,
    onSearchClicked: () -> Unit,
    onMoonlightClicked: () -> Unit,
    onSettingsClicked: () -> Unit,
    onRetryClicked: () -> Unit,
    onTitleClicked: (TitleSummary) -> Unit,
    onTitleFocusChanged: (String, TitleSummary, Boolean) -> Unit,
) {
    val searchButton = remember { FocusRequester() }
    // The poster focused when the user left; saved with the screen, so Back returns to it.
    var lastFocusedPoster by rememberSaveable { mutableStateOf<String?>(null) }
    // Focus lands on the last focused poster, else the first poster of the first row.
    val focusTarget = lastFocusedPoster ?: (state as? HomeUiState.Loaded)?.rows?.firstOrNull()?.let { row ->
        row.titles.firstOrNull()?.let {
            posterKey(
                rowLabel = row.label,
                title = it,
            )
        }
    }
    val posterFocus = remember { FocusRequester() }
    val loaded = state is HomeUiState.Loaded
    LaunchedEffect(loaded) {
        // While rows load (or failed to), Search holds focus so the pad still works.
        if (loaded) withFrameNanos {} // the rows lay out their visible posters first
        if (!loaded || !posterFocus.requestFocus()) searchButton.requestFocus()
    }

    SlothTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize()) {
                HeroBackdrop(
                    url = (state as? HomeUiState.Loaded)?.hero?.backdropUrl,
                    loadImage = loadImage,
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = SCREEN_MARGIN,
                            end = SCREEN_MARGIN,
                            top = 24.dp,
                        ),
                ) {
                    TopBar(
                        searchButton = searchButton,
                        onSearchClicked = onSearchClicked,
                        onMoonlightClicked = onMoonlightClicked,
                        onSettingsClicked = onSettingsClicked,
                    )

                    when (state) {
                        HomeUiState.Loading -> Text(
                            modifier = Modifier.padding(top = 32.dp),
                            text = "Loading…",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        is HomeUiState.Failed -> Column(
                            modifier = Modifier.padding(top = 32.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            TvButton(
                                text = "Retry",
                                onClick = onRetryClicked,
                            )
                        }
                        is HomeUiState.Loaded -> {
                            HeroText(state.hero)

                            Rows(
                                modifier = Modifier.weight(1f),
                            ) { rowModifier ->
                                // Keyed by label, so a row appearing above (Continue watching) keeps focus where it is.
                                state.rows.forEach { row ->
                                    key(row.label) {
                                        TitleRow(
                                            modifier = rowModifier,
                                            label = row.label,
                                            titles = row.titles,
                                            loadPoster = loadImage,
                                            onTitleClicked = onTitleClicked,
                                            restoreKey = focusTarget,
                                            restoreFocus = posterFocus,
                                            onPosterFocused = { lastFocusedPoster = it },
                                            onTitleFocusChanged = { title, isFocused ->
                                                onTitleFocusChanged(row.label, title, isFocused)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The rows, scrolled a whole row at a time: the focused row's label sits at the top, so no poster is ever cut in
 * half there. The next row peeks in below, fading into the canopy. [content] puts the modifier it is given on each
 * row.
 */
@Composable
private fun Rows(
    modifier: Modifier,
    content: @Composable (rowModifier: Modifier) -> Unit,
) {
    // Not a scroll container: one would also scroll the focused poster into view by the least distance, cutting
    // the row above in half. The rows are moved up by hand instead.
    var focusedRowTop by remember { mutableIntStateOf(0) }
    val offset by animateIntAsState(focusedRowTop)

    Box(
        modifier = modifier.clip(VerticalClip),
    ) {
        Column(
            modifier = Modifier
                .wrapContentHeight(
                    align = Alignment.Top,
                    unbounded = true,
                )
                .offset { IntOffset(x = 0, y = -offset) },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            content(
                Modifier.rowSnap { focusedRowTop = it },
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(64.dp)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        1f to SlothColors.Canopy,
                    ),
                ),
        )
    }
}

/** Clips above and below only, so posters still run off the right edge of the screen. */
private val VerticalClip = GenericShape { size, _ ->
    addRect(
        Rect(
            left = -size.width,
            top = 0f,
            right = size.width * 2,
            bottom = size.height,
        ),
    )
}

/** Calls [onFocused] with the row's top, in pixels from the top of the rows, when focus enters it. */
private fun Modifier.rowSnap(onFocused: (Int) -> Unit): Modifier = composed {
    var rowTop by remember { mutableIntStateOf(0) }

    this
        .onPlaced { rowTop = it.positionInParent().y.roundToInt() }
        .onFocusChanged { if (it.hasFocus) onFocused(rowTop) }
}

@Composable
private fun TopBar(
    searchButton: FocusRequester,
    onSearchClicked: () -> Unit,
    onMoonlightClicked: () -> Unit,
    onSettingsClicked: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = "SlothStream",
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(modifier = Modifier.weight(1f))
        TvButton(
            modifier = Modifier.focusRequester(searchButton),
            text = "Search",
            quiet = true,
            onClick = onSearchClicked,
        )
        TvButton(
            text = "Moonlight",
            quiet = true,
            onClick = onMoonlightClicked,
        )
        TvButton(
            text = "Settings",
            quiet = true,
            onClick = onSettingsClicked,
        )
    }
}

/** The focused title's name, facts and synopsis; blank until its details arrive. */
@Composable
private fun HeroText(hero: TitleDetail?) {
    Column(
        modifier = Modifier
            .height(HERO_HEIGHT)
            .padding(top = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (hero == null) return@Column

        Text(
            modifier = Modifier.sharedBetweenScreens(titleKey(hero.summary)),
            text = hero.summary.name,
            style = MaterialTheme.typography.displaySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        TitleFacts(hero)
        Text(
            modifier = Modifier.widthIn(max = 460.dp),
            // TMDB synopses sometimes carry blank lines, which would spend one of the two lines on nothing.
            text = hero.overview
                .replace(Regex("\\s+"), " ")
                .trim(),
            style = MaterialTheme.typography.bodyLarge,
            color = SlothColors.PaleBark.copy(alpha = 0.85f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The focused title's backdrop in the top right, fading into the canopy toward the text and the rows. A new
 * backdrop crossfades in slowly: the screen's one piece of motion that the user did not ask for.
 */
@Composable
private fun BoxScope.HeroBackdrop(
    url: String?,
    loadImage: suspend (String) -> ImageBitmap?,
) {
    Box(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .fillMaxWidth(0.66f)
            .aspectRatio(16f / 9f),
    ) {
        Crossfade(
            targetState = url,
            animationSpec = tween(durationMillis = 700),
        ) { backdropUrl ->
            val backdrop by produceState<ImageBitmap?>(
                initialValue = null,
                key1 = backdropUrl,
            ) {
                value = backdropUrl?.let { loadImage(it) }
            }
            backdrop?.let { image ->
                Image(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (backdropUrl != null) Modifier.sharedBetweenScreens(backdropKey(backdropUrl)) else Modifier),
                    bitmap = image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to SlothColors.Canopy,
                        0.35f to SlothColors.Canopy.copy(alpha = 0.7f),
                        1f to Color.Transparent,
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.4f to Color.Transparent,
                        1f to SlothColors.Canopy,
                    ),
                ),
        )
    }
}

@Preview
@Composable
private fun HomeScreenPreview() {
    val titles = List(8) { index ->
        TitleSummary(
            tmdbId = index,
            type = MediaType.MOVIE,
            name = "Title $index",
            year = 2026,
            posterUrl = null,
        )
    }
    HomeScreen(
        state = HomeUiState.Loaded(
            rows = listOf(
                HomeRow(
                    label = "Trending movies",
                    titles = titles,
                ),
            ),
            hero = TitleDetail(
                summary = titles.first(),
                overview = "A detective in 2015 talks to one in 1989 through an old walkie-talkie.",
                runtimeMinutes = 136,
                genres = emptyList(),
                backdropUrl = null,
                imdbId = null,
                ratings = Ratings(
                    rottenTomatoesPercent = 83,
                    imdbRating = 8.7,
                    tmdbPercent = 83,
                ),
                seasons = emptyList(),
            ),
        ),
        loadImage = { null },
        onSearchClicked = {},
        onMoonlightClicked = {},
        onSettingsClicked = {},
        onRetryClicked = {},
        onTitleClicked = {},
        onTitleFocusChanged = { _, _, _ -> },
    )
}
