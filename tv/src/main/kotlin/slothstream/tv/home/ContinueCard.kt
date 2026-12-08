package slothstream.tv.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import slothstream.shared.MediaType
import slothstream.shared.TitleSummary
import slothstream.shared.WatchProgress
import slothstream.tv.ui.SlothColors
import slothstream.tv.ui.SlothTheme
import slothstream.tv.ui.focusGrow
import slothstream.tv.ui.focusRing
import slothstream.tv.ui.rememberImage

private val CardShape = RoundedCornerShape(6.dp)
private val CARD_WIDTH = 210.dp

/**
 * A Continue watching title: the episode's still (or the movie's backdrop, else its poster) with a progress bar
 * along the bottom, and where the viewer is underneath. Choosing it plays straight away.
 */
@Composable
internal fun ContinueCard(
    modifier: Modifier,
    title: TitleSummary,
    loadImage: suspend (String) -> ImageBitmap?,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val art by rememberImage(
        url = title.backdropUrl ?: title.posterUrl,
        loadImage = loadImage,
    )

    Column(
        modifier = modifier.width(CARD_WIDTH),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .focusGrow(focused = focused)
                .focusRing(focused)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                )
                .focusable(interactionSource = interactionSource),
        ) {
            Box(
                modifier = Modifier
                    .size(
                        width = CARD_WIDTH,
                        height = CARD_WIDTH * 9 / 16,
                    )
                    .clip(CardShape)
                    .background(SlothColors.Raised),
            ) {
                art?.let {
                    Image(
                        modifier = Modifier.fillMaxSize(),
                        bitmap = it,
                        contentDescription = title.name,
                        contentScale = ContentScale.Crop,
                    )
                }
                val fraction = title.progress?.fraction ?: 0f
                if (fraction > 0f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(SlothColors.Text.copy(alpha = 0.25f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .height(3.dp)
                                .background(SlothColors.Accent),
                        )
                    }
                }
            }
        }
        Column(modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = title.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            title.progress?.caption()?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = SlothColors.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** `S1 E2 · Pilot`, or `31 min left` for a movie; the progress bar shows how far into an episode. */
internal fun WatchProgress.caption(): String? =
    listOfNotNull(episode, episodeName ?: minutesLeft?.let { "$it min left" }).joinToString(" · ").ifEmpty { null }

@Preview
@Composable
private fun ContinueCardPreview() {
    SlothTheme {
        ContinueCard(
            modifier = Modifier,
            title = TitleSummary(
                tmdbId = 1,
                type = MediaType.SHOW,
                name = "The Beast in Me",
                year = 2025,
                posterUrl = null,
                progress = WatchProgress(
                    episode = "S1 E2",
                    episodeName = "Just Don't Want to Be Alone",
                    fraction = 0.38f,
                    minutesLeft = 31,
                ),
            ),
            loadImage = { null },
            onClick = {},
        )
    }
}
