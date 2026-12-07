package slothstream.tv.ui

import androidx.compose.desktop.ui.tooling.preview.Preview
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

/** [text] as a QR code, black on white with its quiet zone, for a phone camera to open. */
@Composable
fun QrCode(
    text: String,
    modifier: Modifier = Modifier,
) {
    // Size 0 asks for the smallest matrix, one cell per module; the canvas scales it.
    val matrix = remember(text) {
        QRCodeWriter().encode(
            text,
            BarcodeFormat.QR_CODE,
            0,
            0,
        )
    }

    Canvas(modifier = modifier.background(Color.White)) {
        val cell = size.minDimension / matrix.width

        for (x in 0 until matrix.width) {
            for (y in 0 until matrix.height) {
                if (!matrix[x, y]) continue

                drawRect(
                    color = Color.Black,
                    topLeft = Offset(
                        x = x * cell,
                        y = y * cell,
                    ),
                    size = Size(
                        width = cell,
                        height = cell,
                    ),
                )
            }
        }
    }
}

@Preview
@Composable
private fun QrCodePreview() {
    QrCode(
        modifier = Modifier.size(160.dp),
        text = "http://192.168.4.141:8700/settings",
    )
}
