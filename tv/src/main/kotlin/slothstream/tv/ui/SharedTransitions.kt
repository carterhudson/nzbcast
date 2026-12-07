package slothstream.tv.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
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
fun Modifier.fadeWithScreen(): Modifier = withScreen(
    enter = fadeIn(
        tween(
            durationMillis = SCREEN_MOTION_MILLIS,
            delayMillis = SCREEN_MOTION_MILLIS / 2,
        ),
    ),
    exit = fadeOut(tween(durationMillis = SCREEN_MOTION_MILLIS / 2)),
)

/** Slides down off the screen as it fades, and back up on return: Home's rows making way for a title. */
@Composable
fun Modifier.slideWithScreen(): Modifier = withScreen(
    enter = slideInVertically(tween(durationMillis = SCREEN_MOTION_MILLIS)) { it / 2 } +
        fadeIn(tween(durationMillis = SCREEN_MOTION_MILLIS)),
    exit = slideOutVertically(tween(durationMillis = SCREEN_MOTION_MILLIS)) { it / 2 } +
        fadeOut(tween(durationMillis = SCREEN_MOTION_MILLIS)),
)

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
