package slothstream.tv.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Rows (or page sections), scrolled a whole row at a time: the focused row's top sits at the top, so nothing is
 * ever cut in half there. The next row peeks in below, fading into the canopy. [content] puts the modifier it is
 * given on each row. Home's rows and the detail page use it.
 */
@Composable
internal fun SnappingRows(
    modifier: Modifier,
    content: @Composable (rowModifier: Modifier) -> Unit,
) {
    // Not a scroll container: one would also scroll the focused poster into view by the least distance, cutting
    // the row above in half. The rows are moved up by hand instead.
    var focusedRowTop by remember { mutableIntStateOf(0) }
    val offset by animateIntAsState(focusedRowTop)

    Box(
        modifier = modifier.clip(VerticalClip),
    ) {
        Column(
            modifier = Modifier
                .wrapContentHeight(
                    align = Alignment.Top,
                    unbounded = true,
                )
                .offset { IntOffset(x = 0, y = -offset) },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            content(
                Modifier.rowSnap { focusedRowTop = it },
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(64.dp)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        1f to SlothColors.Background,
                    ),
                ),
        )
    }
}

/** Clips above and below only, so posters still run off the right edge of the screen. */
private val VerticalClip = GenericShape { size, _ ->
    addRect(
        Rect(
            left = -size.width,
            top = 0f,
            right = size.width * 2,
            bottom = size.height,
        ),
    )
}

/** Calls [onFocused] with the row's top, in pixels from the top of the rows, when focus enters it. */
private fun Modifier.rowSnap(onFocused: (Int) -> Unit): Modifier = composed {
    var rowTop by remember { mutableIntStateOf(0) }

    this
        .onPlaced { rowTop = it.positionInParent().y.roundToInt() }
        .onFocusChanged { if (it.hasFocus) onFocused(rowTop) }
}
