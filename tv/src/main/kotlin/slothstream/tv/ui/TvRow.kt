package slothstream.tv.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Horizontal margin of every screen (the overscan-safe area). Screens pad their content by this much. */
val SCREEN_MARGIN = 48.dp

/** Extra inset past the margin, so a focused item that grows is not clipped at the first or last position. */
private val FOCUS_ROOM = 12.dp

/**
 * The horizontal list for every row on a TV screen. It reaches past its parent's padding to the screen edges, so
 * items scroll off-screen instead of being cut at the margin, starts aligned with the content above it, and keeps
 * the focused item inset from both edges while scrolling. Place it inside a screen padded by [SCREEN_MARGIN].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun <T> TvRow(
    items: List<T>,
    key: (T) -> Any,
    modifier: Modifier = Modifier,
    spacing: Dp = 16.dp,
    verticalPadding: Dp = 16.dp,
    itemContent: @Composable (T) -> Unit,
) {
    val inset = SCREEN_MARGIN + FOCUS_ROOM
    val insetPx = with(LocalDensity.current) { inset.toPx() }
    CompositionLocalProvider(LocalBringIntoViewSpec provides remember(insetPx) { KeepAwayFromEdges(insetPx) }) {
        LazyRow(
            modifier = modifier.bleedIntoScreenMargins(),
            horizontalArrangement = Arrangement.spacedBy(spacing),
            contentPadding = PaddingValues(
                horizontal = inset,
                vertical = verticalPadding,
            ),
        ) {
            items(
                items = items,
                key = key,
            ) { item -> itemContent(item) }
        }
    }
}

/** Widens the row past its parent's padding to the screen edges. */
private fun Modifier.bleedIntoScreenMargins() = layout { measurable, constraints ->
    val margin = SCREEN_MARGIN.roundToPx()
    val placeable = measurable.measure(
        constraints.copy(
            minWidth = constraints.minWidth + 2 * margin,
            maxWidth = constraints.maxWidth + 2 * margin,
        ),
    )
    layout(
        width = constraints.maxWidth,
        height = placeable.height,
    ) {
        placeable.place(
            x = -margin,
            y = 0,
        )
    }
}

/**
 * Scrolls so the focused item stays [margin] from either edge, the same inset the row starts with, instead of the
 * default of scrolling only until the item touches the edge.
 */
@OptIn(ExperimentalFoundationApi::class)
private class KeepAwayFromEdges(private val margin: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(
        offset: Float,
        size: Float,
        containerSize: Float,
    ): Float {
        val pastStart = offset - margin
        val pastEnd = offset + size - (containerSize - margin)
        return when {
            pastStart < 0 -> pastStart
            pastEnd > 0 -> pastEnd
            else -> 0f
        }
    }
}
