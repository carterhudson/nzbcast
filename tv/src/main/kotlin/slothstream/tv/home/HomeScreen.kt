package slothstream.tv.home

import slothstream.tv.ui.SnappingRows
import slothstream.tv.ui.SlothColors
import slothstream.tv.ui.slideWithScreen
import slothstream.tv.ui.fadeWithScreen
import slothstream.tv.ui.ScreenBackground
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import slothstream.shared.HomeRow
import slothstream.shared.MediaType
import slothstream.shared.Ratings
import slothstream.shared.TitleDetail
import slothstream.shared.TitleSummary
import slothstream.tv.ui.SCREEN_MARGIN
import slothstream.tv.ui.SlothTheme
import slothstream.tv.ui.TvButton

@Composable
fun HomeScreen(
    state: HomeUiState,
    loadImage: suspend (String) -> ImageBitmap?,
    onSearchClicked: () -> Unit,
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
        // See-through, so the backdrop morphing in from the screen before shows; ScreenBackground fades in under it.
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Transparent,
            contentColor = SlothColors.PaleBark,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                ScreenBackground()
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
                        modifier = Modifier.fadeWithScreen(),
                        searchButton = searchButton,
                        onSearchClicked = onSearchClicked,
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

                            SnappingRows(
                                modifier = Modifier
                                    .weight(1f)
                                    .slideWithScreen(),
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
        onSettingsClicked = {},
        onRetryClicked = {},
        onTitleClicked = {},
        onTitleFocusChanged = { _, _, _ -> },
    )
}
