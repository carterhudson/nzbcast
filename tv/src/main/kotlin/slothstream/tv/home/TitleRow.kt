package slothstream.tv.home

import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import slothstream.shared.TitleSummary
import slothstream.tv.ui.SlothColors
import slothstream.tv.ui.TvRow

private val PosterShape = RoundedCornerShape(6.dp)
private val FocusRingShape = RoundedCornerShape(10.dp)

/** A labelled row of posters. */
@Composable
@OptIn(ExperimentalFoundationApi::class)
fun TitleRow(
    label: String,
    titles: List<TitleSummary>,
    loadPoster: suspend (String) -> ImageBitmap?,
    onTitleClicked: (TitleSummary) -> Unit,
    restoreKey: String? = null,
    restoreFocus: FocusRequester? = null,
    onPosterFocused: (String) -> Unit = {},
    onTitleFocusChanged: (TitleSummary, Boolean) -> Unit = { _, _ -> },
) {
    // When focus enters the row, scroll the whole row (label and posters) into view, not only the poster.
    val rowInView = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .bringIntoViewRequester(rowInView)
            .onFocusChanged { if (it.hasFocus) scope.launch { rowInView.bringIntoView() } },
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
            PosterCard(
                modifier = Modifier
                    .then(if (posterKey == restoreKey && restoreFocus != null) Modifier.focusRequester(restoreFocus) else Modifier)
                    .onFocusChanged {
                        if (it.isFocused) onPosterFocused(posterKey)
                        onTitleFocusChanged(title, it.isFocused)
                    },
                title = title,
                loadPoster = loadPoster,
                onClick = { onTitleClicked(title) },
            )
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
    val poster by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = title.posterUrl,
    ) {
        value = title.posterUrl?.let { loadPoster(it) }
    }

    Box(
        modifier = modifier
            .scale(if (focused) 1.06f else 1f)
            .border(
                width = 2.dp,
                color = if (focused) SlothColors.Ochre else Color.Transparent,
                shape = FocusRingShape,
            )
            .padding(4.dp)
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
                .background(SlothColors.Understory),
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
