package nzbcast.tv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/**
 * Draws text as a QR code for a phone to scan. The TV provides one; a browser needs none, since its viewer can click
 * the address, so there it stays null and screens show the address alone.
 */
val LocalQrCode = staticCompositionLocalOf<(@Composable (modifier: Modifier, text: String) -> Unit)?> { null }
