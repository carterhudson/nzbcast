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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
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
import slothstream.shared.SeasonSummary

private val StillShape = RoundedCornerShape(6.dp)

/** A row of season tabs over a row of episode cards, both moved through with the D-pad. */
@Composable
fun EpisodesSection(
    seasons: List<SeasonSummary>,
    selectedSeason: Int,
    episodes: EpisodesState,
    loadImage: suspend (String) -> ImageBitmap?,
    selectedSeasonFocus: FocusRequester,
    onSeasonClicked: (Int) -> Unit,
    onEpisodeClicked: (EpisodeSummary) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
        ) {
            items(
                items = seasons,
                key = { it.number },
            ) { season ->
                SeasonTab(
                    modifier = if (season.number == selectedSeason) Modifier.focusRequester(selectedSeasonFocus) else Modifier,
                    season = season,
                    selected = season.number == selectedSeason,
                    onClick = { onSeasonClicked(season.number) },
                )
            }
        }
        when (episodes) {
            EpisodesState.Loading -> Text("Loading episodes…")
            is EpisodesState.Failed -> Text(episodes.message)
            is EpisodesState.Loaded -> LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                // Room for the focused card to grow without being clipped.
                contentPadding = PaddingValues(
                    horizontal = 8.dp,
                    vertical = 10.dp,
                ),
            ) {
                items(
                    items = episodes.episodes,
                    key = { "${it.season}-${it.number}" },
                ) { episode ->
                    EpisodeCard(
                        episode = episode,
                        loadImage = loadImage,
                        onClick = { onEpisodeClicked(episode) },
                    )
                }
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
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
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
        text = season.name,
        style = MaterialTheme.typography.titleSmall,
        color = if (selected || focused) Color.White else Color.LightGray,
        maxLines = 1,
    )
}

@Composable
private fun EpisodeCard(
    episode: EpisodeSummary,
    loadImage: suspend (String) -> ImageBitmap?,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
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
        }
        Text(
            text = "${episode.number}. ${episode.name}",
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
