package slothstream.tv.detail

import slothstream.tv.ui.LoadingIndicator
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import slothstream.tv.ui.SlothTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import slothstream.shared.EpisodeSummary
import slothstream.shared.MediaType
import slothstream.shared.Ratings
import slothstream.shared.SeasonSummary
import slothstream.shared.TitleDetail
import slothstream.shared.TitleSummary
import slothstream.tv.home.TitleRow
import slothstream.tv.ui.SCREEN_MARGIN
import androidx.compose.ui.graphics.Color
import slothstream.tv.ui.ScreenBackground
import slothstream.tv.ui.SlothColors
import slothstream.tv.ui.factsKey
import slothstream.tv.ui.fadeWithScreen
import slothstream.tv.ui.SnappingRows
import slothstream.tv.ui.TitleFacts
import slothstream.tv.ui.TvButton
import slothstream.tv.ui.TitleHeading
import slothstream.tv.ui.sharedBetweenScreens

@Composable
fun DetailScreen(
    state: DetailUiState,
    loadImage: suspend (String) -> ImageBitmap?,
    onPlayClicked: () -> Unit,
    onContinueClicked: () -> Unit,
    onStartOverClicked: () -> Unit,
    onSourcesClicked: () -> Unit,
    onMyListClicked: () -> Unit,
    onRetryClicked: () -> Unit,
    onSeasonClicked: (Int) -> Unit,
    onEpisodeClicked: (EpisodeSummary) -> Unit,
    onEpisodeFocusChanged: (EpisodeSummary, Boolean) -> Unit,
    onSeasonFocusChanged: (Int, Boolean) -> Unit,
    onTitleClicked: (TitleSummary) -> Unit,
) {
    val primaryAction = remember { FocusRequester() }
    LaunchedEffect(state::class) { primaryAction.requestFocus() }
    val detail = (state as? DetailUiState.Loaded)?.detail
    val summary = when (state) {
        is DetailUiState.Loading -> state.summary
        is DetailUiState.Loaded -> state.detail.summary
        is DetailUiState.Failed -> state.summary
    }

    SlothTheme {
        // See-through, so the backdrop morphing in from the screen before shows; ScreenBackground fades in under it.
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Transparent,
            contentColor = SlothColors.Text,
        ) {
            Box {
                ScreenBackground()
                detail?.backdropUrl?.let { url ->
                    DetailBackdrop(
                        url = url,
                        loadImage = loadImage,
                    )
                }

                // Two sections: the title with its episodes, which fills the screen, then More like this.
                SnappingRows(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = SCREEN_MARGIN,
                            end = SCREEN_MARGIN,
                            top = 40.dp,
                        ),
                ) { sectionModifier ->
                    Column(
                        modifier = sectionModifier.padding(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(0.55f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TitleHeading(
                                summary = summary,
                                logoUrl = detail?.logoUrl,
                                loadImage = loadImage,
                                logoSize = DpSize(width = 460.dp, height = 100.dp),
                            )
                            if (detail != null) {
                                TitleFacts(
                                detail = detail,
                                modifier = Modifier.sharedBetweenScreens(factsKey(summary)),
                            )
                                detail.genres
                                    .take(3)
                                    .takeIf { it.isNotEmpty() }
                                    ?.let { genres ->
                                        Text(
                                            modifier = Modifier.fadeWithScreen(),
                                            text = genres.joinToString(", "),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = SlothColors.Muted,
                                        )
                                    }
                            }
                        }

                        when (state) {
                            is DetailUiState.Loading -> LoadingIndicator()
                            is DetailUiState.Failed -> {
                                Text(state.message)
                                TvButton(
                                    modifier = Modifier.focusRequester(primaryAction),
                                    text = "Retry",
                                    onClick = onRetryClicked,
                                )
                            }
                            is DetailUiState.Loaded -> {
                                // Only the overview keeps to the left of the backdrop; the buttons take the width they need.
                                Column(
                                    modifier = Modifier.fadeWithScreen(),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    Box(modifier = Modifier.fillMaxWidth(0.55f)) {
                                        ExpandableOverview(
                                            text = state.detail.overview,
                                            collapsedLines = if (state.selectedSeason == null) 5 else 3,
                                        )
                                    }
                                    ActionButtons(
                                        state = state,
                                        primaryAction = primaryAction,
                                        onPlayClicked = onPlayClicked,
                                        onContinueClicked = onContinueClicked,
                                        onStartOverClicked = onStartOverClicked,
                                        onSourcesClicked = onSourcesClicked,
                                        onMyListClicked = onMyListClicked,
                                    )
                                    // Episode status shows on its card; here only when that card is not on screen.
                                    if (!state.statusIsOnCard()) {
                                        if (state.playStatus is PlayStatus.Finding) LoadingIndicator()
                                        failureText(state.playStatus)?.let {
                                            Text(
                                                text = it,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.error,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }

                                if (state.selectedSeason != null && state.episodes != null) {
                                    Box(modifier = Modifier.fadeWithScreen()) {
                                        EpisodesSection(
                                            seasons = state.detail.seasons,
                                            selectedSeason = state.selectedSeason,
                                            episodes = state.episodes,
                                            loadImage = loadImage,
                                            // A Continue button takes first focus when there is one.
                                            selectedSeasonFocus = primaryAction.takeIf { state.detail.resume == null },
                                            playStatus = state.playStatus,
                                            onSeasonClicked = onSeasonClicked,
                                            onEpisodeClicked = onEpisodeClicked,
                                            onEpisodeFocusChanged = onEpisodeFocusChanged,
                                            onSeasonFocusChanged = onSeasonFocusChanged,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    (state as? DetailUiState.Loaded)
                        ?.detail
                        ?.similar
                        ?.takeIf { it.isNotEmpty() }
                        ?.let { similar ->
                            TitleRow(
                                modifier = sectionModifier.fadeWithScreen(),
                                label = "More like this",
                                titles = similar,
                                loadPoster = loadImage,
                                onTitleClicked = onTitleClicked,
                            )
                        }
                }
            }
        }
    }
}

@Preview
@Composable
private fun DetailScreenPreview() {
    val summary = TitleSummary(
        tmdbId = 1,
        type = MediaType.SHOW,
        name = "Severance",
        year = 2022,
        posterUrl = null,
    )
    DetailScreen(
        state = DetailUiState.Loaded(
            TitleDetail(
                summary = summary,
                overview = "Mark leads a team of office workers whose memories have been surgically divided.",
                runtimeMinutes = 55,
                genres = listOf("Drama", "Mystery", "Sci-Fi & Fantasy"),
                backdropUrl = null,
                imdbId = "tt11280740",
                ratings = Ratings(
                    rottenTomatoesPercent = 97,
                    imdbRating = 8.7,
                    tmdbPercent = 87,
                ),
                seasons = listOf(
                    SeasonSummary(
                        number = 1,
                        name = "Season 1",
                        episodeCount = 9,
                    ),
                ),
            ),
        ),
        loadImage = { null },
        onPlayClicked = {},
        onContinueClicked = {},
        onStartOverClicked = {},
        onSourcesClicked = {},
        onMyListClicked = {},
        onRetryClicked = {},
        onSeasonClicked = {},
        onEpisodeClicked = {},
        onEpisodeFocusChanged = { _, _ -> },
        onSeasonFocusChanged = { _, _ -> },
        onTitleClicked = {},
    )
}
