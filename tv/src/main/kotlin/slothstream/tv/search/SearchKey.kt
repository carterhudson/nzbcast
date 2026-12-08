package slothstream.tv.search

import androidx.compose.foundation.background
import slothstream.tv.ui.focusGrow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.unit.dp
import slothstream.tv.ui.SlothColors

private val KeyShape = RoundedCornerShape(10.dp)

/** One key of the on-screen keyboard, filled like the app's buttons: ochre when focused. */
@Composable
internal fun SearchKey(
    modifier: Modifier = Modifier,
    label: String,
    wide: Boolean = false,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    Box(
        modifier = modifier
            .size(
                width = if (wide) 128.dp else 40.dp,
                height = 40.dp,
            )
            .focusGrow(
                focused = focused,
                scale = 1.1f,
            )
            .clip(KeyShape)
            .background(if (focused) SlothColors.Accent else SlothColors.Raised)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .focusable(interactionSource = interactionSource),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = if (focused) SlothColors.Background else SlothColors.Text,
        )
    }
}
