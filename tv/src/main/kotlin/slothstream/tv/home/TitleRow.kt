package slothstream.tv.home

import slothstream.tv.ui.rememberImage
import slothstream.tv.ui.focusGrow
import slothstream.tv.ui.focusRing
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import slothstream.shared.TitleSummary
import slothstream.tv.ui.SlothColors
import slothstream.tv.ui.TvRow

private val PosterShape = RoundedCornerShape(6.dp)

/** A labelled row of posters; [wide] rows (Continue watching) show backdrops with progress instead. */
@Composable
fun TitleRow(
    modifier: Modifier = Modifier,
    label: String,
    titles: List<TitleSummary>,
    loadPoster: suspend (String) -> ImageBitmap?,
    onTitleClicked: (TitleSummary) -> Unit,
    restoreKey: String? = null,
    restoreFocus: FocusRequester? = null,
    onPosterFocused: (String) -> Unit = {},
    onTitleFocusChanged: (TitleSummary, Boolean) -> Unit = { _, _ -> },
    wide: Boolean = false,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.headlineSmall,
        )
        TvRow(
            items = titles,
            key = { "${it.type}-${it.tmdbId}" },
            spacing = 10.dp,
            verticalPadding = 12.dp,
        ) { title ->
            val posterKey = posterKey(
                rowLabel = label,
                title = title,
            )
            val cardModifier = Modifier
                .then(if (posterKey == restoreKey && restoreFocus != null) Modifier.focusRequester(restoreFocus) else Modifier)
                .onFocusChanged {
                    if (it.isFocused) onPosterFocused(posterKey)
                    onTitleFocusChanged(title, it.isFocused)
                }
            if (wide) {
                ContinueCard(
                    modifier = cardModifier,
                    title = title,
                    loadImage = loadPoster,
                    onClick = { onTitleClicked(title) },
                )
            } else {
                PosterCard(
                    modifier = cardModifier,
                    title = title,
                    loadPoster = loadPoster,
                    onClick = { onTitleClicked(title) },
                )
            }
        }
    }
}

/** A poster; focused, it grows a little inside an ochre ring with a gap of background around the art. */
@Composable
private fun PosterCard(
    modifier: Modifier,
    title: TitleSummary,
    loadPoster: suspend (String) -> ImageBitmap?,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val poster by rememberImage(
        url = title.posterUrl,
        loadImage = loadPoster,
    )

    Box(
        modifier = modifier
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
    ) {
        Box(
            modifier = Modifier
                .size(
                    width = 112.dp,
                    height = 168.dp,
                )
                .clip(PosterShape)
                .background(SlothColors.Raised),
            contentAlignment = Alignment.Center,
        ) {
            val image = poster
            if (image != null) {
                Image(
                    modifier = Modifier.fillMaxSize(),
                    bitmap = image,
                    contentDescription = title.name,
                    contentScale = ContentScale.Crop,
                )
            } else {
                Text(
                    modifier = Modifier.padding(10.dp),
                    text = title.name,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Label included: the same title can sit in two rows. */
internal fun posterKey(
    rowLabel: String,
    title: TitleSummary,
) = "$rowLabel|${title.type}-${title.tmdbId}"
