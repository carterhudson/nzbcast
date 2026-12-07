package slothstream.tv.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.sp

/** Fraunces (soft, 72 pt optical size) for titles and row headings. */
val Fraunces = FontFamily(
    Font(
        resource = "fonts/Fraunces72ptSoft-Regular.ttf",
        weight = FontWeight.Normal,
    ),
    Font(
        resource = "fonts/Fraunces72ptSoft-SemiBold.ttf",
        weight = FontWeight.SemiBold,
    ),
)

/** Atkinson Hyperlegible for everything read at a glance from the couch. */
val Atkinson = FontFamily(
    Font(
        resource = "fonts/AtkinsonHyperlegible-Regular.ttf",
        weight = FontWeight.Normal,
    ),
    Font(
        resource = "fonts/AtkinsonHyperlegible-Bold.ttf",
        weight = FontWeight.Bold,
    ),
)

private val defaults = Typography()

/** Display and headline styles are Fraunces; title, body and label styles are Atkinson Hyperlegible. */
private val SlothTypography = Typography(
    displayLarge = defaults.displayLarge.fraunces(),
    displayMedium = defaults.displayMedium.fraunces(),
    displaySmall = defaults.displaySmall.fraunces(),
    headlineLarge = defaults.headlineLarge.fraunces(),
    headlineMedium = defaults.headlineMedium.fraunces(),
    headlineSmall = defaults.headlineSmall.fraunces(),
    titleLarge = defaults.titleLarge.atkinson(),
    titleMedium = defaults.titleMedium.atkinson(),
    titleSmall = defaults.titleSmall.atkinson(),
    bodyLarge = defaults.bodyLarge.atkinson(),
    bodyMedium = defaults.bodyMedium.atkinson(),
    bodySmall = defaults.bodySmall.atkinson(),
    labelLarge = defaults.labelLarge.atkinson(),
    labelMedium = defaults.labelMedium.atkinson(),
    labelSmall = defaults.labelSmall.atkinson(),
)

private fun TextStyle.fraunces() = copy(
    fontFamily = Fraunces,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = 0.sp,
)

private fun TextStyle.atkinson() = copy(fontFamily = Atkinson)

@Composable
fun SlothTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = SlothColors.Ochre,
            onPrimary = SlothColors.Canopy,
            background = SlothColors.Canopy,
            onBackground = SlothColors.PaleBark,
            surface = SlothColors.Canopy,
            onSurface = SlothColors.PaleBark,
            surfaceVariant = SlothColors.Understory,
            onSurfaceVariant = SlothColors.Lichen,
            outline = SlothColors.Lichen,
        ),
        typography = SlothTypography,
        content = content,
    )
}
