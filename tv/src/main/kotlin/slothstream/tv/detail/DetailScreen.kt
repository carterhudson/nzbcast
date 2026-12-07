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
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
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
import slothstream.tv.home.TvButton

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
) {
    val primaryAction = remember { FocusRequester() }
    LaunchedEffect(state::class) { primaryAction.requestFocus() }
    val detail = (state as? DetailUiState.Loaded)?.detail
    val summary = when (state) {
        is DetailUiState.Loading -> state.summary
        is DetailUiState.Loaded -> state.detail.summary
        is DetailUiState.Failed -> state.summary
    }
    MaterialTheme(colorScheme = darkColorScheme()) {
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
                            horizontal = 48.dp,
                            vertical = 27.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                Text(
                    text = summary.name,
                    style = MaterialTheme.typography.displaySmall,
                )
                Column(
                    modifier = Modifier.fillMaxWidth(0.55f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FactsList(
                        facts = facts(
                            summary = summary,
                            detail = detail,
                        ),
                    )
                    detail?.ratings?.let { RatingsLine(it) }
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
                                        color = if (failed) MaterialTheme.colorScheme.error else Color.LightGray,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                        }
                    }
                }
                if (state is DetailUiState.Loaded && state.selectedSeason != null && state.episodes != null) {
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
    Text(
        text = when {
            state.detail.watched -> "✓ Watched   ·   Hold ✕ to mark unwatched"
            isMovie -> "Hold ✕ to mark watched"
            else -> "Hold ✕ to mark watched: here the series, on a season or episode just that"
        },
        style = MaterialTheme.typography.bodyMedium,
        color = Color.Gray,
    )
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
            .border(
                border = BorderStroke(
                    width = if (focused) 2.dp else 0.dp,
                    color = if (focused) Color.White else Color.Transparent,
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
    image?.let {
        Image(
            modifier = Modifier.fillMaxSize(),
            bitmap = it,
            contentDescription = null,
            contentScale = ContentScale.Crop,
        )
    }
    // Darken the left side so the text stays readable over any backdrop.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.horizontalGradient(listOf(Color.Black, Color.Black.copy(alpha = 0.85f), Color.Transparent))),
    )
}

@Composable
private fun RatingsLine(ratings: Ratings) {
    val parts = listOfNotNull(
        ratings.rottenTomatoesPercent?.let { "Rotten Tomatoes $it%" },
        ratings.imdbRating?.let { "IMDb $it" },
    )
    if (parts.isEmpty()) return
    Text(
        text = parts.joinToString("   ·   "),
        style = MaterialTheme.typography.titleMedium,
    )
}

private fun facts(
    summary: TitleSummary,
    detail: TitleDetail?,
): List<String> = listOfNotNull(
    summary.year?.toString(),
    detail?.runtimeMinutes?.let { minutes -> if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m" },
    detail?.seasons?.count { it.number > 0 }?.takeIf { it > 0 }?.let { if (it == 1) "1 season" else "$it seasons" },
    detail?.genres?.take(3)?.joinToString(", ")?.takeIf { it.isNotEmpty() },
)

/** One fact per line. */
@Composable
private fun FactsList(facts: List<String>) {
    Column {
        facts.forEach { fact ->
            Text(
                text = fact,
                style = MaterialTheme.typography.titleMedium,
                color = Color.LightGray,
            )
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
    )
}
