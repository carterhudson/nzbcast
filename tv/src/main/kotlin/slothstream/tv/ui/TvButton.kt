package slothstream.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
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

private val ButtonShape = RoundedCornerShape(50)

/**
 * A button driven by focus, not a pointer: focused, it fills with ochre. A [quiet] button (the top navigation) has
 * no fill until focused, so it does not compete with the content.
 */
@Composable
fun TvButton(
    modifier: Modifier = Modifier,
    text: String,
    quiet: Boolean = false,
    /** The screen's main action: filled with the accent even unfocused, and ringed when focused. */
    primary: Boolean = false,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    val background = when {
        focused || primary -> SlothColors.Accent
        quiet -> Color.Transparent
        else -> SlothColors.Raised
    }
    val textColor = when {
        focused || primary -> SlothColors.Background
        quiet -> SlothColors.Muted
        else -> SlothColors.Text
    }

    Box(
        modifier = modifier
            .border(
                width = 2.dp,
                color = if (primary && focused) SlothColors.Text else Color.Transparent,
                shape = ButtonShape,
            )
            .padding(3.dp)
            .clip(ButtonShape)
            .background(background)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .focusable(interactionSource = interactionSource)
            .padding(
                horizontal = 18.dp,
                vertical = 8.dp,
            ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            color = textColor,
            maxLines = 1,
            softWrap = false,
        )
    }
}
