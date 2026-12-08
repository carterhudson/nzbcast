package slothstream.tv.ui

import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * The canopy behind a screen, fading in by itself rather than with the whole screen, so a backdrop shared with
 * the screen before stays solid while it moves.
 */
@Composable
fun BoxScope.ScreenBackground() {
    Box(
        modifier = Modifier
            .matchParentSize()
            // Fades in over the screen before, but never out: two half-faded backgrounds would let black through.
            .withScreen(
                enter = fadeIn(tween(durationMillis = SCREEN_MOTION_MILLIS)),
                exit = ExitTransition.None,
            )
            .background(SlothColors.Background),
    )
}
