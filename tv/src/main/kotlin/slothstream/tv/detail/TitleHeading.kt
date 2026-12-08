package slothstream.tv.detail

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import slothstream.shared.TitleSummary
import slothstream.tv.ui.rememberImage
import slothstream.tv.ui.sharedBetweenScreens
import slothstream.tv.ui.titleKey

/**
 * The title's TMDB logo when it has one, else its name in type. The name shows until the logo loads, so the title
 * flying in from the screen before lands as text and the logo fades in over it.
 */
@Composable
internal fun TitleHeading(
    summary: TitleSummary,
    logoUrl: String?,
    loadImage: suspend (String) -> ImageBitmap?,
) {
    val logo by rememberImage(
        url = logoUrl,
        loadImage = loadImage,
    )
    Box(modifier = Modifier.sharedBetweenScreens(titleKey(summary))) {
        Crossfade(
            targetState = logo,
            animationSpec = tween(300),
        ) { image ->
            if (image != null) {
                Image(
                    modifier = Modifier
                        .padding(bottom = 12.dp) // a logo has no line spacing of its own
                        .widthIn(max = 520.dp)
                        .heightIn(max = 140.dp),
                    bitmap = image,
                    contentDescription = summary.name,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart,
                )
            } else {
                Text(
                    text = summary.name,
                    style = MaterialTheme.typography.displaySmall,
                )
            }
        }
    }
}
