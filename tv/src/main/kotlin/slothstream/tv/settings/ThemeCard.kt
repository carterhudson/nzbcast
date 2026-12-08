package slothstream.tv.settings

import androidx.compose.foundation.background
import slothstream.tv.ui.focusGrow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import slothstream.tv.ui.Palette
import slothstream.tv.ui.SlothColors
import slothstream.tv.ui.focusRing

private val CardShape = RoundedCornerShape(10.dp)

/** A small screen drawn in [theme]'s colours, so the choice is seen rather than read; the one in use says so. */
@Composable
fun ThemeCard(
    theme: Palette,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    Column(
        modifier = Modifier
            .focusGrow(
                focused = focused,
                scale = 1.04f,
            )
            .focusRing(focused)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .focusable(interactionSource = interactionSource),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            modifier = Modifier
                .size(
                    width = 200.dp,
                    height = 112.dp,
                )
                .clip(CardShape)
                .background(theme.background)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Bar(
                width = 110,
                height = 12,
                color = theme.text,
            )
            Bar(
                width = 150,
                height = 6,
                color = theme.muted,
            )
            Bar(
                width = 120,
                height = 6,
                color = theme.muted,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Bar(
                width = 56,
                height = 20,
                color = theme.accent,
            )
                Bar(
                width = 56,
                height = 20,
                color = theme.raised,
            )
            }
        }
        Text(
            modifier = Modifier.padding(start = 4.dp),
            text = if (selected) "${theme.name} · In use" else theme.name,
            style = MaterialTheme.typography.titleMedium,
            color = if (selected) SlothColors.Accent else SlothColors.Text,
        )
    }
}

@Composable
private fun Bar(
    width: Int,
    height: Int,
    color: Color,
) {
    Box(
        modifier = Modifier
            .size(
                width = width.dp,
                height = height.dp,
            )
            .clip(RoundedCornerShape(3.dp))
            .background(color),
    )
}
