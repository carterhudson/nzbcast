package nzbcast.tv.detail

import nzbcast.tv.ui.rememberImage
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import nzbcast.tv.ui.AppColors
import nzbcast.tv.ui.backdropKey
import nzbcast.tv.ui.sharedBetweenScreens

/** The backdrop, full bleed, fading into the canopy behind the text and toward the bottom. */
@Composable
internal fun DetailBackdrop(
    url: String,
    loadImage: suspend (String) -> ImageBitmap?,
) {
    val image by rememberImage(
        url = url,
        loadImage = loadImage,
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .sharedBetweenScreens(
                key = backdropKey(url),
                inFront = false,
            ),
    ) {
        image?.let {
            Image(
                modifier = Modifier.fillMaxSize(),
                bitmap = it,
                contentDescription = null,
                contentScale = ContentScale.Crop,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to AppColors.Background,
                        0.35f to AppColors.Background.copy(alpha = 0.85f),
                        0.8f to AppColors.Background.copy(alpha = 0.15f),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.45f to Color.Transparent,
                        1f to AppColors.Background,
                    ),
                ),
        )
    }
}
