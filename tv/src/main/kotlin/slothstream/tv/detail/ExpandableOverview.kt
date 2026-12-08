package slothstream.tv.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import slothstream.tv.ui.SlothColors

/** Truncated synopsis; focus it and press Cross to show or hide the rest. */
@Composable
internal fun ExpandableOverview(
    text: String,
    collapsedLines: Int,
) {
    var expanded by remember(text) { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    Text(
        modifier = Modifier
            .offset(x = (-6).dp) // the focus border sits in the margin, so the text lines up with the title
            .border(
                border = BorderStroke(
                    width = if (focused) 2.dp else 0.dp,
                    color = if (focused) SlothColors.Accent else Color.Transparent,
                ),
                shape = RoundedCornerShape(6.dp),
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { expanded = !expanded },
            )
            .focusable(interactionSource = interactionSource)
            .padding(6.dp),
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        maxLines = if (expanded) Int.MAX_VALUE else collapsedLines,
        overflow = TextOverflow.Ellipsis,
    )
}
