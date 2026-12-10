package nzbcast.tv.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import nzbcast.tv.resources.Res
import nzbcast.tv.resources.inter_bold
import nzbcast.tv.resources.inter_regular
import org.jetbrains.compose.resources.Font

/** Inter throughout: plain, open shapes that stay legible from the couch, with an unslashed zero. */
@Composable
private fun interFamily(): FontFamily = FontFamily(
    Font(
        resource = Res.font.inter_regular,
        weight = FontWeight.Normal,
    ),
    Font(
        resource = Res.font.inter_bold,
        weight = FontWeight.Bold,
    ),
)

/** Display and headline styles are bold; title, body and label styles regular. */
private fun appTypography(inter: FontFamily): Typography {
    val defaults = Typography()
    val heading: TextStyle.() -> TextStyle = {
        copy(
            fontFamily = inter,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.sp,
        )
    }
    val body: TextStyle.() -> TextStyle = { copy(fontFamily = inter) }
    return Typography(
        displayLarge = defaults.displayLarge.heading(),
        displayMedium = defaults.displayMedium.heading(),
        displaySmall = defaults.displaySmall.heading(),
        headlineLarge = defaults.headlineLarge.heading(),
        headlineMedium = defaults.headlineMedium.heading(),
        headlineSmall = defaults.headlineSmall.heading(),
        titleLarge = defaults.titleLarge.body(),
        titleMedium = defaults.titleMedium.body(),
        titleSmall = defaults.titleSmall.body(),
        bodyLarge = defaults.bodyLarge.body(),
        bodyMedium = defaults.bodyMedium.body(),
        bodySmall = defaults.bodySmall.body(),
        labelLarge = defaults.labelLarge.body(),
        labelMedium = defaults.labelMedium.body(),
        labelSmall = defaults.labelSmall.body(),
    )
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val inter = interFamily()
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
        typography = remember(inter) { appTypography(inter) },
        content = content,
    )
}
