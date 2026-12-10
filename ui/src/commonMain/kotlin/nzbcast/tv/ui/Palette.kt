package nzbcast.tv.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/** A theme's five colours: one ground, one raised surface, one accent kept for focus and progress, two inks. */
data class Palette(
    val name: String,
    val background: Color,
    val raised: Color,
    val accent: Color,
    val text: Color,
    val muted: Color,
) {
    companion object {
        val Canopy = Palette(
            name = "Canopy",
            background = Color(0xFF1F2E25),
            raised = Color(0xFF2B3B31),
            accent = Color(0xFFE0B45E),
            text = Color(0xFFF2EBDD),
            muted = Color(0xFFA9B5A0),
        )
        val Ember = Palette(
            name = "Ember",
            background = Color(0xFF141414),
            raised = Color(0xFF232323),
            accent = Color(0xFFF0644A),
            text = Color(0xFFF5F1EC),
            muted = Color(0xFFAAA39C),
        )
        val Tide = Palette(
            name = "Tide",
            background = Color(0xFF0E1A24),
            raised = Color(0xFF1A2A37),
            accent = Color(0xFF5CC8C2),
            text = Color(0xFFEAF2F5),
            muted = Color(0xFF94A9B6),
        )
        val Dusk = Palette(
            name = "Dusk",
            background = Color(0xFF1D1725),
            raised = Color(0xFF2B2335),
            accent = Color(0xFFF2A27E),
            text = Color(0xFFF4ECEF),
            muted = Color(0xFFB4A6B9),
        )
        val all = listOf(Canopy, Ember, Tide, Dusk)

        /** The palette called [name]; Canopy for an unknown or missing name. */
        fun named(name: String?): Palette = all.firstOrNull { it.name == name } ?: Canopy
    }
}

/** The palette every screen draws with; Main provides the viewer's choice, previews get Canopy. */
val LocalPalette = compositionLocalOf { Palette.Canopy }

/** [target], with each colour fading to its new value when the viewer picks another theme. */
@Composable
fun animatePalette(target: Palette): Palette {
    @Composable
    fun Color.fade(label: String) = animateColorAsState(
        targetValue = this,
        animationSpec = tween(durationMillis = 400),
        label = label,
    ).value
    return target.copy(
        background = target.background.fade("background"),
        raised = target.raised.fade("raised"),
        accent = target.accent.fade("accent"),
        text = target.text.fade("text"),
        muted = target.muted.fade("muted"),
    )
}

/** `RRGGBB`, as the mpv controls script takes its colours. */
fun Color.rgbHex(): String = (toArgb() and 0xFFFFFF).toString(16).uppercase().padStart(6, '0')
