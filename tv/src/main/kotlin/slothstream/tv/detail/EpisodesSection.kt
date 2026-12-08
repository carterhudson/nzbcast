package slothstream.tv.detail

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.expandVertically
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibility
import slothstream.tv.ui.LoadingIndicator
import slothstream.tv.ui.focusGrow
import slothstream.tv.ui.rememberImage
import slothstream.tv.ui.focusRing
import androidx.compose.ui.focus.onFocusChanged
import slothstream.tv.ui.SlothColors
import slothstream.tv.ui.TvButton

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
        seasons.firstOrNull { it.number == selectedSeason }
            ?.takeIf { it.episodeCount > 0 && it.watchedEpisodeCount > 0 }
            ?.let { season ->
                Text(
                    text = "${minOf(season.watchedEpisodeCount, season.episodeCount)} of ${season.episodeCount} watched",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlothColors.Muted,
                )
            }
        when (episodes) {
            EpisodesState.Loading -> LoadingIndicator()
            is EpisodesState.Failed -> Text(episodes.message)
            is EpisodesState.Loaded -> TvRow(
                items = episodes.episodes,
                key = { "${it.season}-${it.number}" },
                spacing = 12.dp,
                verticalPadding = 10.dp,
            ) { episode ->
                EpisodeCard(
                    episode = episode,
                    status = playStatus.takeIf { it.isFor(episode) },
                    loadImage = loadImage,
                    onClick = { onEpisodeClicked(episode) },
                    onFocusChanged = { onEpisodeFocusChanged(episode, it) },
                )
            }
        }
    }
}

/** A season as a quiet text button; the selected one keeps a fill so it reads as chosen. */
@Composable
private fun SeasonTab(
    modifier: Modifier,
    season: SeasonSummary,
    selected: Boolean,
    onClick: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
) {
    val watched = season.episodeCount > 0 && season.watchedEpisodeCount >= season.episodeCount

    TvButton(
        modifier = modifier.onFocusChanged { onFocusChanged(it.isFocused) },
        text = (if (watched) "✓ " else "") + season.name,
        quiet = !selected,
        onClick = onClick,
    )
}

@Composable
private fun EpisodeCard(
    episode: EpisodeSummary,
    status: PlayStatus?,
    loadImage: suspend (String) -> ImageBitmap?,
    onClick: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val currentOnFocusChanged by rememberUpdatedState(onFocusChanged)
    LaunchedEffect(focused) { currentOnFocusChanged(focused) }
    val still by rememberImage(
        url = episode.stillUrl,
        loadImage = loadImage,
    )
    Column(
        modifier = Modifier
            .width(184.dp)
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
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(99.dp) // 16:9 at 176 dp wide
                .clip(StillShape)
                .background(SlothColors.Raised),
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
                        .background(SlothColors.Accent),
                )
            }
            if (episode.watchedFraction >= 1.0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(SlothColors.Background),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "✓",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlothColors.Accent,
                    )
                }
            }
            if (status is PlayStatus.Finding) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(SlothColors.Background.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingIndicator(size = 28.dp)
                }
            }
        }
        Text(
            text = "${episode.number}. ${episode.name}",
            style = MaterialTheme.typography.titleSmall,
            color = if (focused) SlothColors.Text else SlothColors.Muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        // Only the focused episode says more, so the row stays a row of pictures.
        AnimatedVisibility(
            visible = focused,
            enter = fadeIn(tween(200)) + expandVertically(tween(200)),
            exit = fadeOut(tween(150)) + shrinkVertically(tween(150)),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                episode.runtimeMinutes?.let { minutes ->
                    Text(
                        text = "$minutes min",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlothColors.Muted,
                    )
                }
                if (episode.overview.isNotBlank()) {
                    Text(
                        text = episode.overview,
                        style = MaterialTheme.typography.bodySmall,
                        color = SlothColors.Muted,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        status?.let(::failureText)?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun PlayStatus.isFor(episode: EpisodeSummary): Boolean {
    val target = target as? PlayTarget.Episode ?: return false
    return target.season == episode.season && target.episode == episode.number
}
