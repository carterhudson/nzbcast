package slothstream.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density

/** Android TV's layout width: a TV screen is 960 x 540 dp whatever its pixel count. */
private const val TV_WIDTH_DP = 960f

/**
 * Sizes everything relative to the screen, so the UI reads the same on a 1080p or 4K TV.
 * Under cage the display reports a scale of 1, which would make 1 dp one physical pixel.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TvDensity(content: @Composable () -> Unit) {
    val widthPx = LocalWindowInfo.current.containerSize.width
    if (widthPx == 0) return content()
    CompositionLocalProvider(
        LocalDensity provides Density(
            density = widthPx / TV_WIDTH_DP,
            fontScale = 1f,
        ),
        content = content,
    )
}
