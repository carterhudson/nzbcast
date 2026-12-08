package slothstream.tv.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

private val FocusRingShape = RoundedCornerShape(10.dp)

/** An ochre ring around a focused card, with a gap of background between it and the art. */
@Composable
fun Modifier.focusRing(focused: Boolean): Modifier = this
    .border(
        width = 2.dp,
        color = if (focused) SlothColors.Accent else Color.Transparent,
        shape = FocusRingShape,
    )
    .padding(4.dp)

/** Grows a focused card by [scale], easing in and out rather than jumping. */
@Composable
fun Modifier.focusGrow(
    focused: Boolean,
    scale: Float = 1.06f,
): Modifier {
    val current by animateFloatAsState(
        targetValue = if (focused) scale else 1f,
        animationSpec = tween(durationMillis = 160),
        label = "focus grow",
    )
    return graphicsLayer {
        scaleX = current
        scaleY = current
    }
}
