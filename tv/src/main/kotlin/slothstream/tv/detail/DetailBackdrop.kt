package slothstream.tv.detail

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import slothstream.tv.ui.SlothColors
import slothstream.tv.ui.backdropKey
import slothstream.tv.ui.sharedBetweenScreens

/** The backdrop, full bleed, fading into the canopy behind the text and toward the bottom. */
@Composable
internal fun DetailBackdrop(
    url: String,
    loadImage: suspend (String) -> ImageBitmap?,
) {
    val image by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = url,
    ) {
        value = loadImage(url)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .sharedBetweenScreens(backdropKey(url)),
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
                        0f to SlothColors.Canopy,
                        0.35f to SlothColors.Canopy.copy(alpha = 0.85f),
                        0.8f to SlothColors.Canopy.copy(alpha = 0.15f),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.45f to Color.Transparent,
                        1f to SlothColors.Canopy,
                    ),
                ),
        )
    }
}
