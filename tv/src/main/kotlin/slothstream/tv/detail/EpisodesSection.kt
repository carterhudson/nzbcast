package slothstream.tv.detail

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import slothstream.shared.EpisodeSummary
import slothstream.shared.PlayTarget
import slothstream.shared.SeasonSummary
import slothstream.tv.ui.TvRow

private val StillShape = RoundedCornerShape(6.dp)

/** A row of season tabs over a row of episode cards, both moved through with the D-pad. */
@Composable
fun EpisodesSection(
    seasons: List<SeasonSummary>,
    selectedSeason: Int,
    episodes: EpisodesState,
    loadImage: suspend (String) -> ImageBitmap?,
    selectedSeasonFocus: FocusRequester?,
    playStatus: PlayStatus,
    onSeasonClicked: (Int) -> Unit,
    onEpisodeClicked: (EpisodeSummary) -> Unit,
    onEpisodeFocusChanged: (EpisodeSummary, Boolean) -> Unit,
    onSeasonFocusChanged: (Int, Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TvRow(
            items = seasons,
            key = { it.number },
            spacing = 8.dp,
            verticalPadding = 4.dp,
        ) { season ->
            SeasonTab(
                modifier = if (season.number == selectedSeason && selectedSeasonFocus != null) {
                    Modifier.focusRequester(selectedSeasonFocus)
                } else {
                    Modifier
                },
                season = season,
                selected = season.number == selectedSeason,
                onClick = { onSeasonClicked(season.number) },
                onFocusChanged = { onSeasonFocusChanged(season.number, it) },
            )
        }
        when (episodes) {
            EpisodesState.Loading -> Text("Loading episodes…")
            is EpisodesState.Failed -> Text(episodes.message)
            is EpisodesState.Loaded -> TvRow(
                items = episodes.episodes,
                key = { "${it.season}-${it.number}" },
                spacing = 12.dp,
                verticalPadding = 10.dp,
            ) { episode ->
                EpisodeCard(
                    episode = episode,
                    status = statusText(playStatus)?.takeIf { playStatus.isFor(episode) },
                    loadImage = loadImage,
                    onClick = { onEpisodeClicked(episode) },
                    onFocusChanged = { onEpisodeFocusChanged(episode, it) },
                )
            }
        }
    }
}

@Composable
private fun SeasonTab(
    modifier: Modifier,
    season: SeasonSummary,
    selected: Boolean,
    onClick: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val currentOnFocusChanged by rememberUpdatedState(onFocusChanged)
    LaunchedEffect(focused) { currentOnFocusChanged(focused) }
    Text(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Color.White.copy(alpha = 0.2f) else Color.Transparent)
            .border(
                border = BorderStroke(
                    width = if (focused) 2.dp else 0.dp,
                    color = Color.White,
                ),
                shape = RoundedCornerShape(50),
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .focusable(interactionSource = interactionSource)
            .padding(
                horizontal = 12.dp,
                vertical = 4.dp,
            ),
        text = (if (season.episodeCount > 0 && season.watchedEpisodeCount >= season.episodeCount) "✓ " else "") +
            season.name,
        style = MaterialTheme.typography.titleSmall,
        color = if (selected || focused) Color.White else Color.LightGray,
        maxLines = 1,
    )
}

@Composable
private fun EpisodeCard(
    episode: EpisodeSummary,
    status: Pair<String, Boolean>?,
    loadImage: suspend (String) -> ImageBitmap?,
    onClick: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val currentOnFocusChanged by rememberUpdatedState(onFocusChanged)
    LaunchedEffect(focused) { currentOnFocusChanged(focused) }
    val still by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = episode.stillUrl,
    ) {
        value = episode.stillUrl?.let { loadImage(it) }
    }
    Column(
        modifier = Modifier
            .width(176.dp)
            .scale(if (focused) 1.06f else 1f)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .focusable(interactionSource = interactionSource),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(99.dp) // 16:9 at 176 dp wide
                .clip(StillShape)
                .border(
                    border = BorderStroke(
                        width = if (focused) 3.dp else 0.dp,
                        color = Color.White,
                    ),
                    shape = StillShape,
                )
                .background(Color.DarkGray),
        ) {
            still?.let {
                Image(
                    modifier = Modifier.fillMaxWidth(),
                    bitmap = it,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                )
            }
            if (episode.watchedFraction > 0) {
                // Progress along the bottom edge; full width once watched.
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth(episode.watchedFraction.toFloat().coerceIn(0.05f, 1f))
                        .height(4.dp)
                        .background(Color(0xFFE50914)),
                )
            }
        }
        Text(
            text = (if (episode.watchedFraction >= 1.0) "✓ " else "") + "${episode.number}. ${episode.name}",
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        status?.let { (text, failed) ->
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = if (failed) MaterialTheme.colorScheme.error else Color.LightGray,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun PlayStatus.isFor(episode: EpisodeSummary): Boolean {
    val target = when (this) {
        PlayStatus.Idle -> return false
        is PlayStatus.Finding -> target
        is PlayStatus.Failed -> target
    } as? PlayTarget.Episode ?: return false
    return target.season == episode.season && target.episode == episode.number
}
