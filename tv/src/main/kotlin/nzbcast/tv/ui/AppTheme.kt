package nzbcast.tv.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.sp

/** Inter throughout: plain, open shapes that stay legible from the couch, with an unslashed zero. */
val Inter = FontFamily(
    Font(
        resource = "fonts/Inter-Regular.ttf",
        weight = FontWeight.Normal,
    ),
    Font(
        resource = "fonts/Inter-Bold.ttf",
        weight = FontWeight.Bold,
    ),
)

private val defaults = Typography()

/** Display and headline styles are bold; title, body and label styles regular. */
private val AppTypography = Typography(
    displayLarge = defaults.displayLarge.heading(),
    displayMedium = defaults.displayMedium.heading(),
    displaySmall = defaults.displaySmall.heading(),
    headlineLarge = defaults.headlineLarge.heading(),
    headlineMedium = defaults.headlineMedium.heading(),
    headlineSmall = defaults.headlineSmall.heading(),
    titleLarge = defaults.titleLarge.inter(),
    titleMedium = defaults.titleMedium.inter(),
    titleSmall = defaults.titleSmall.inter(),
    bodyLarge = defaults.bodyLarge.inter(),
    bodyMedium = defaults.bodyMedium.inter(),
    bodySmall = defaults.bodySmall.inter(),
    labelLarge = defaults.labelLarge.inter(),
    labelMedium = defaults.labelMedium.inter(),
    labelSmall = defaults.labelSmall.inter(),
)

private fun TextStyle.heading() = copy(
    fontFamily = Inter,
    fontWeight = FontWeight.Bold,
    letterSpacing = 0.sp,
)

private fun TextStyle.inter() = copy(fontFamily = Inter)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = AppColors.Accent,
            onPrimary = AppColors.Background,
            background = AppColors.Background,
            onBackground = AppColors.Text,
            surface = AppColors.Background,
            onSurface = AppColors.Text,
            surfaceVariant = AppColors.Raised,
            onSurfaceVariant = AppColors.Muted,
            outline = AppColors.Muted,
        ),
        typography = AppTypography,
        content = content,
    )
}
