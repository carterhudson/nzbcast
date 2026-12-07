package slothstream.tv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap

/** The image at [url], once loaded; null while it loads, when it cannot be loaded, or when there is no [url]. */
@Composable
fun rememberImage(
    url: String?,
    loadImage: suspend (String) -> ImageBitmap?,
): State<ImageBitmap?> = produceState(
    initialValue = null,
    key1 = url,
) {
    value = url?.let { loadImage(it) }
}
