package slothstream.tv.pairing

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import slothstream.tv.ui.LocalPalette
import slothstream.tv.ui.SlothTheme

/**
 * A Bluetooth badge for the corner of the screen: a ring pulses out from it while the box looks for a controller in
 * pairing mode, and holds still while one pairs.
 */
@Composable
internal fun PairingIndicator(
    state: PairingUiState,
    modifier: Modifier = Modifier,
) {
    val pairing = state is PairingUiState.Pairing || state is PairingUiState.Paired
    val pulse by rememberInfiniteTransition(label = "pairing pulse").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 1600,
                easing = LinearOutSlowInEasing,
            ),
        ),
        label = "pairing pulse",
    )
    val palette = LocalPalette.current
    Canvas(modifier = modifier.size(72.dp)) {
        val badgeRadius = size.minDimension / 4
        val ring = Stroke(width = 3.dp.toPx())
        if (pairing) {
            drawCircle(
                color = palette.accent,
                radius = badgeRadius + 6.dp.toPx(),
                style = ring,
            )
        } else {
            drawCircle(
                color = palette.accent,
                radius = badgeRadius * (1f + pulse),
                alpha = 1f - pulse,
                style = ring,
            )
        }
        drawCircle(
            color = palette.raised,
            radius = badgeRadius,
        )
        drawBluetoothRune(
            height = badgeRadius * 1.1f,
            color = palette.text,
        )
    }
}

/** The Bluetooth rune, [height] tall, centred: drawn rather than taken from an icon set this app does not ship. */
private fun DrawScope.drawBluetoothRune(
    height: Float,
    color: Color,
) {
    // On a 24-unit grid, the rune runs from y = 2 to y = 22.
    val unit = height / 20
    fun point(x: Float, y: Float) = Offset(
        x = center.x + (x - 12) * unit,
        y = center.y + (y - 12) * unit,
    )
    val path = Path().apply {
        listOf(
            point(7f, 7f),
            point(17f, 17f),
            point(12f, 22f),
            point(12f, 2f),
            point(17f, 7f),
            point(7f, 17f),
        ).forEachIndexed { index, offset ->
            if (index == 0) moveTo(offset.x, offset.y) else lineTo(offset.x, offset.y)
        }
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(
            width = 2.5.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        ),
    )
}

@Preview
@Composable
private fun PairingIndicatorPreview() {
    SlothTheme {
        Surface {
            Row(
                modifier = Modifier.padding(24.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                PairingIndicator(PairingUiState.Searching)
                PairingIndicator(PairingUiState.Pairing("DualSense Wireless Controller"))
            }
        }
    }
}
