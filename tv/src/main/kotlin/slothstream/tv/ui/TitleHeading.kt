package slothstream.tv.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import slothstream.shared.TitleSummary

/**
 * The title's TMDB logo when it has one, else its name in type. While the logo loads its space stays empty, and it
 * fades in once it arrives; the name shows only when there is no logo or it cannot be loaded. The logo is scaled to
 * fit [logoSize] and sits on its bottom left, on the line that follows.
 */
@Composable
fun TitleHeading(
    summary: TitleSummary,
    logoUrl: String?,
    loadImage: suspend (String) -> ImageBitmap?,
    logoSize: DpSize,
    maxLines: Int = Int.MAX_VALUE,
) {
    // Loading until the load finishes, then the logo, or null for no logo.
    val logo by produceState<LogoLoad>(
        initialValue = if (logoUrl == null) LogoLoad.Done(null) else LogoLoad.Loading,
        key1 = logoUrl,
    ) {
        value = LogoLoad.Done(logoUrl?.let { loadImage(it) })
    }
    val image = (logo as? LogoLoad.Done)?.image
    val alpha by animateFloatAsState(
        targetValue = if (image != null) 1f else 0f,
        animationSpec = tween(400),
    )

    Box(modifier = Modifier.sharedBetweenScreens(titleKey(summary))) {
        when {
            logo == LogoLoad.Loading -> Box(modifier = Modifier.size(logoSize))
            image != null -> Image(
                modifier = Modifier
                    .size(logoSize)
                    .graphicsLayer { this.alpha = alpha },
                bitmap = image,
                contentDescription = summary.name,
                contentScale = ContentScale.Fit,
                alignment = Alignment.BottomStart,
            )
            else -> Text(
                text = summary.name,
                style = MaterialTheme.typography.displaySmall,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private sealed interface LogoLoad {
    data object Loading : LogoLoad

    data class Done(val image: ImageBitmap?) : LogoLoad
}
