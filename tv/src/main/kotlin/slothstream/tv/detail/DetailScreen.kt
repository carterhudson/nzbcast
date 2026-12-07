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
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import slothstream.shared.MediaType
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
    onRetryClicked: () -> Unit,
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
                        .fillMaxWidth(0.55f)
                        .padding(
                            horizontal = 48.dp,
                            vertical = 27.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = summary.name,
                        style = MaterialTheme.typography.displaySmall,
                    )
                    Text(
                        text = factsLine(
                            summary = summary,
                            detail = detail,
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.LightGray,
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
                            Text(
                                text = state.detail.overview,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis,
                            )
                            TvButton(
                                modifier = Modifier.focusRequester(primaryAction),
                                text = if (state.playStatus == PlayStatus.Finding) "Finding a source…" else "Play",
                                onClick = onPlayClicked,
                            )
                            (state.playStatus as? PlayStatus.Failed)?.let {
                                Text(
                                    text = it.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (state.detail.seasons.isNotEmpty()) SeasonList(state.detail.seasons)
                        }
                    }
                }
            }
        }
    }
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

@Composable
private fun SeasonList(seasons: List<SeasonSummary>) {
    // ponytail: read-only list; becomes a focusable season and episode picker when playback lands.
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        seasons.take(8).forEach { season ->
            Text(
                text = "${season.name} (${season.episodeCount})",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.LightGray,
            )
        }
    }
}

private fun factsLine(
    summary: TitleSummary,
    detail: TitleDetail?,
): String = listOfNotNull(
    summary.year?.toString(),
    detail?.runtimeMinutes?.let { minutes -> if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m" },
    detail?.seasons?.count { it.number > 0 }?.takeIf { it > 0 }?.let { if (it == 1) "1 season" else "$it seasons" },
    detail?.genres?.take(3)?.joinToString(", ")?.takeIf { it.isNotEmpty() },
).joinToString("   ·   ")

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
        onRetryClicked = {},
    )
}
