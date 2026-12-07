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

/** Atkinson Hyperlegible throughout: made to be read at a glance, which is how a TV is read from the couch. */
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

/** Display and headline styles are bold; title, body and label styles regular. */
private val SlothTypography = Typography(
    displayLarge = defaults.displayLarge.heading(),
    displayMedium = defaults.displayMedium.heading(),
    displaySmall = defaults.displaySmall.heading(),
    headlineLarge = defaults.headlineLarge.heading(),
    headlineMedium = defaults.headlineMedium.heading(),
    headlineSmall = defaults.headlineSmall.heading(),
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

private fun TextStyle.heading() = copy(
    fontFamily = Atkinson,
    fontWeight = FontWeight.Bold,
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
