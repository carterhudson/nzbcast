package slothstream.tv.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import slothstream.shared.TitleSummary

/** Set by the navigation host in Main.kt; null in previews and screen renders, where nothing animates. */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

/** The screen's own enter and exit, from the navigation host's AnimatedContent. */
val LocalScreenVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** How long the parts of a screen that are not shared take to move in or out. */
const val SCREEN_MOTION_MILLIS = 350

/**
 * Marks this element as the same thing on two screens, so moving between them morphs it from one place and size
 * to the other, crossfading the two. Elements with the same [key] pair up. [inFront] draws it above everything while
 * it moves (a title); without it, it stays at its own depth, under the screen's text (a backdrop).
 */
@Composable
@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.sharedBetweenScreens(
    key: String,
    inFront: Boolean = true,
): Modifier {
    val transitionScope = LocalSharedTransitionScope.current ?: return this
    val visibilityScope = LocalScreenVisibilityScope.current ?: return this

    return with(transitionScope) {
        this@sharedBetweenScreens.sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = visibilityScope,
            renderInOverlayDuringTransition = inFront,
        )
    }
}

/** Fades in once the shared elements are on their way, and out quickly: text that only one screen has. */
@Composable
fun Modifier.fadeWithScreen(): Modifier = moveWithScreen(
    enterDelayMillis = SCREEN_MOTION_MILLIS / 2,
    exitMillis = SCREEN_MOTION_MILLIS / 2,
    slideFraction = 0f,
)

/** Slides down off the screen as it fades, and back up on return: Home's rows making way for a title. */
@Composable
fun Modifier.slideWithScreen(): Modifier = moveWithScreen(
    enterDelayMillis = 0,
    exitMillis = SCREEN_MOTION_MILLIS,
    slideFraction = 0.5f,
)

/**
 * Fades (and slides by [slideFraction] of its height) with the screen's enter and exit. Drawn with modulated alpha
 * rather than the stock fadeIn, which fades through an offscreen layer the size of the element and so cuts off the
 * posters running past the right edge of a row until the fade ends.
 */
@Composable
private fun Modifier.moveWithScreen(
    enterDelayMillis: Int,
    exitMillis: Int,
    slideFraction: Float,
): Modifier {
    val visibilityScope = LocalScreenVisibilityScope.current ?: return this
    val shown by visibilityScope.transition.animateFloat(
        transitionSpec = {
            if (targetState == EnterExitState.Visible) {
                tween(
                    durationMillis = SCREEN_MOTION_MILLIS,
                    delayMillis = enterDelayMillis,
                )
            } else {
                tween(durationMillis = exitMillis)
            }
        },
    ) { if (it == EnterExitState.Visible) 1f else 0f }

    return graphicsLayer {
        alpha = shown
        translationY = (1f - shown) * slideFraction * size.height
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
}

@Composable
internal fun Modifier.withScreen(
    enter: EnterTransition,
    exit: ExitTransition,
): Modifier {
    val visibilityScope = LocalScreenVisibilityScope.current ?: return this
    return with(visibilityScope) {
        this@withScreen.animateEnterExit(
            enter = enter,
            exit = exit,
        )
    }
}

/** The key that pairs a title's backdrop across screens. */
fun backdropKey(url: String) = "backdrop-$url"

/** The key that pairs a title's name across screens. */
fun titleKey(title: TitleSummary) = "title-${title.type}-${title.tmdbId}"

/** The key that pairs a title's year, length and ratings across screens. */
fun factsKey(title: TitleSummary) = "facts-${title.type}-${title.tmdbId}"
