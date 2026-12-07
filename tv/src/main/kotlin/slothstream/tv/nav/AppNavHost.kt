package slothstream.tv.nav

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.SaveableStateHolder
import slothstream.tv.ui.LocalScreenVisibilityScope
import slothstream.tv.ui.LocalSharedTransitionScope

/** How long one screen takes to fade into the next. */
private const val SCREEN_FADE_MILLIS = 250

/**
 * Shows [navigator]'s current screen with [content]. Screens crossfade, and an element marked sharedBetweenScreens
 * (a title's backdrop and name) moves from where it was on the old screen to where it is on the new one.
 */
@Composable
@OptIn(ExperimentalSharedTransitionApi::class)
fun AppNavHost(
    navigator: Navigator,
    screenStates: SaveableStateHolder,
    content: @Composable (Screen) -> Unit,
) {
    SharedTransitionLayout {
        AnimatedContent(
            targetState = navigator.current,
            transitionSpec = {
                val screens = listOf(initialState, targetState)
                // Home and a title share a backdrop and name; the screens' own parts move (see slideWithScreen and
                // fadeWithScreen) rather than the whole screen fading, which would fade the backdrop too.
                if (screens.any { it == Screen.Home } && screens.any { it is Screen.Detail }) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    fadeIn(tween(durationMillis = SCREEN_FADE_MILLIS)) togetherWith
                        fadeOut(tween(durationMillis = SCREEN_FADE_MILLIS))
                }
            },
        ) { screen ->
            CompositionLocalProvider(
                LocalSharedTransitionScope provides this@SharedTransitionLayout,
                LocalScreenVisibilityScope provides this,
            ) {
                screenStates.SaveableStateProvider(screen.stateKey) {
                    content(screen)
                }
            }
        }
    }
}
