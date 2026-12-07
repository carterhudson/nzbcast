package slothstream.tv.detail

import androidx.compose.desktop.ui.tooling.preview.Preview
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import slothstream.tv.ui.SlothTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import slothstream.shared.EpisodeSummary
import slothstream.shared.MediaType
import slothstream.shared.PlayTarget
import slothstream.shared.ResumePoint
import slothstream.shared.Ratings
import slothstream.shared.SeasonSummary
import slothstream.shared.TitleDetail
import slothstream.shared.TitleSummary
import slothstream.tv.home.TitleRow
import slothstream.tv.ui.SCREEN_MARGIN
import slothstream.tv.ui.SlothColors
import slothstream.tv.ui.TitleFacts
import slothstream.tv.ui.TvButton
import slothstream.tv.ui.backdropKey
import slothstream.tv.ui.sharedBetweenScreens
import slothstream.tv.ui.titleKey

@Composable
fun DetailScreen(
    state: DetailUiState,
    loadImage: suspend (String) -> ImageBitmap?,
    onPlayClicked: () -> Unit,
    onContinueClicked: () -> Unit,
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
        Surface(modifier = Modifier.fillMaxSize()) {
            Box {
                detail?.backdropUrl?.let { url ->
                    Backdrop(
                        url = url,
                        loadImage = loadImage,
                    )
                }

                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(
                            start = SCREEN_MARGIN,
                            end = SCREEN_MARGIN,
                            top = 40.dp,
                            bottom = 24.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(0.55f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            modifier = Modifier.sharedBetweenScreens(titleKey(summary)),
                            text = summary.name,
                            style = MaterialTheme.typography.displaySmall,
                        )
                        if (detail != null) {
                            TitleFacts(detail)
                            detail.genres
                                .take(3)
                                .takeIf { it.isNotEmpty() }
                                ?.let { genres ->
                                    Text(
                                        text = genres.joinToString(", "),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = SlothColors.Lichen,
                                    )
                                }
                        }
                    }

                    when (state) {
                        is DetailUiState.Loading -> Text("Loading…")
                        is DetailUiState.Failed -> {
                            Text(state.message)
                            TvButton(
                                modifier = Modifier.focusRequester(primaryAction),
                                text = "Retry",
                                onClick = onRetryClicked,
                            )
                        }
                        is DetailUiState.Loaded -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(0.55f),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                ExpandableOverview(
                                    text = state.detail.overview,
                                    collapsedLines = if (state.selectedSeason == null) 5 else 3,
                                )
                                ActionButtons(
                                    state = state,
                                    primaryAction = primaryAction,
                                    onPlayClicked = onPlayClicked,
                                    onContinueClicked = onContinueClicked,
                                    onMyListClicked = onMyListClicked,
                                )
                                // Episode status shows on its card; here only when that card is not on screen.
                                statusText(state.playStatus)
                                    ?.takeIf { !state.statusIsOnCard() }
                                    ?.let { (text, failed) ->
                                        Text(
                                            text = text,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (failed) MaterialTheme.colorScheme.error else SlothColors.Lichen,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                            }

                            if (state.selectedSeason != null && state.episodes != null) {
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
                            // ponytail: movies only. A show's page already scrolls through its episodes; add the
                            // row there too once the page snaps whole sections like Home's rows.
                            if (state.selectedSeason == null && state.detail.similar.isNotEmpty()) {
                                TitleRow(
                                    label = "More like this",
                                    titles = state.detail.similar,
                                    loadPoster = loadImage,
                                    onTitleClicked = onTitleClicked,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Continue (when there is progress), Play (movies), and the My List toggle. Shows have no Play button: they play
 * from their episode cards. The first button takes [primaryAction].
 */
@Composable
private fun ActionButtons(
    state: DetailUiState.Loaded,
    primaryAction: FocusRequester,
    onPlayClicked: () -> Unit,
    onContinueClicked: () -> Unit,
    onMyListClicked: () -> Unit,
) {
    val resume = state.detail.resume
    val isMovie = state.selectedSeason == null
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        if (resume != null) {
            TvButton(
                modifier = Modifier.focusRequester(primaryAction),
                text = continueLabel(resume),
                onClick = onContinueClicked,
            )
        }
        if (isMovie) {
            TvButton(
                modifier = if (resume == null) Modifier.focusRequester(primaryAction) else Modifier,
                text = if (resume == null) "Play" else "Start over",
                onClick = onPlayClicked,
            )
        }
        TvButton(
            text = if (state.detail.inMyList) "✓ My List" else "+ My List",
            onClick = onMyListClicked,
        )
    }
    if (state.detail.watched) {
        Text(
            text = "✓ Watched",
            style = MaterialTheme.typography.bodyMedium,
            color = SlothColors.Lichen,
        )
    }
}

/** The status line for [status] and whether it is a failure; null when idle. */
internal fun statusText(status: PlayStatus): Pair<String, Boolean>? = when (status) {
    PlayStatus.Idle -> null
    is PlayStatus.Finding -> "Finding a source…" to false
    is PlayStatus.Failed -> status.message to true
}

/** True when the status belongs to an episode of the season on screen, whose card shows it. */
private fun DetailUiState.Loaded.statusIsOnCard(): Boolean {
    val target = when (val status = playStatus) {
        PlayStatus.Idle -> return false
        is PlayStatus.Finding -> status.target
        is PlayStatus.Failed -> status.target
    }
    return target is PlayTarget.Episode && target.season == selectedSeason
}

private fun continueLabel(resume: ResumePoint): String {
    val episode = (resume.target as? PlayTarget.Episode)?.let { "S%02dE%02d".format(it.season, it.episode) }
    val from = resume.positionSeconds.takeIf { it > 0 }?.let { "from ${formatClock(it)}" }
    return listOfNotNull(if (from == null) "Play" else "Resume", episode, from).joinToString(" ")
}

/** Truncated synopsis; focus it and press Cross to show or hide the rest. */
@Composable
private fun ExpandableOverview(
    text: String,
    collapsedLines: Int,
) {
    var expanded by remember(text) { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    Text(
        modifier = Modifier
            .offset(x = (-6).dp) // the focus border sits in the margin, so the text lines up with the title
            .border(
                border = BorderStroke(
                    width = if (focused) 2.dp else 0.dp,
                    color = if (focused) SlothColors.Ochre else Color.Transparent,
                ),
                shape = RoundedCornerShape(6.dp),
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { expanded = !expanded },
            )
            .focusable(interactionSource = interactionSource)
            .padding(6.dp),
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        maxLines = if (expanded) Int.MAX_VALUE else collapsedLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** The backdrop, full bleed, fading into the canopy behind the text and toward the bottom. */
@Composable
private fun Backdrop(
    url: String,
    loadImage: suspend (String) -> ImageBitmap?,
) {
    val image by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = url,
    ) {
        value = loadImage(url)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .sharedBetweenScreens(backdropKey(url)),
    ) {
        image?.let {
            Image(
                modifier = Modifier.fillMaxSize(),
                bitmap = it,
                contentDescription = null,
                contentScale = ContentScale.Crop,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to SlothColors.Canopy,
                        0.35f to SlothColors.Canopy.copy(alpha = 0.85f),
                        0.8f to SlothColors.Canopy.copy(alpha = 0.15f),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.45f to Color.Transparent,
                        1f to SlothColors.Canopy,
                    ),
                ),
        )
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
        onMyListClicked = {},
        onRetryClicked = {},
        onSeasonClicked = {},
        onEpisodeClicked = {},
        onEpisodeFocusChanged = { _, _ -> },
        onSeasonFocusChanged = { _, _ -> },
        onTitleClicked = {},
    )
}
