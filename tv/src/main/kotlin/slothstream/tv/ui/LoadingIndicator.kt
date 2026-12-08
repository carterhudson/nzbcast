package slothstream.tv.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** An ochre spinner, shown wherever something is on its way in place of words saying so. */
@Composable
fun LoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
) {
    CircularProgressIndicator(
        modifier = modifier.size(size),
        color = SlothColors.Ochre,
        trackColor = SlothColors.Understory,
        strokeWidth = size / 10,
    )
}
