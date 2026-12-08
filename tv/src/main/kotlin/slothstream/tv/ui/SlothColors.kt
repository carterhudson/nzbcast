package slothstream.tv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

/** The current [Palette]'s colours by role. */
object SlothColors {
    /** The ground behind every screen. */
    val Background: Color
        @Composable @ReadOnlyComposable get() = LocalPalette.current.background

    /** Raised surfaces and unfocused cards. */
    val Raised: Color
        @Composable @ReadOnlyComposable get() = LocalPalette.current.raised

    /** Focus and progress only. */
    val Accent: Color
        @Composable @ReadOnlyComposable get() = LocalPalette.current.accent

    /** Main text. */
    val Text: Color
        @Composable @ReadOnlyComposable get() = LocalPalette.current.text

    /** Secondary text and metadata. */
    val Muted: Color
        @Composable @ReadOnlyComposable get() = LocalPalette.current.muted
}
