package nzbcast.tv.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import nzbcast.tv.ui.AppColors
import nzbcast.tv.ui.AppTheme

private val ArrowIcon = strokeIcon("M19 12H5M12 19l-7-7 7-7")

/** Back for a mouse, where there is no Back button: a tap target only, so the D-pad never stops on it. */
@Composable
fun BackArrow(
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(AppColors.Raised)
            .pointerInput(onClick) { detectTapGestures { onClick() } },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            modifier = Modifier.size(18.dp),
            imageVector = ArrowIcon,
            contentDescription = "Back",
            tint = AppColors.Text,
        )
    }
}

@Preview
@Composable
private fun BackArrowPreview() {
    AppTheme {
        BackArrow(
            modifier = Modifier,
            onClick = {},
        )
    }
}
