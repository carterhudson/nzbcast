package slothstream.tv.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import slothstream.shared.TitleSummary

/** Set by the navigation host in Main.kt; null in previews and screen renders, where nothing animates. */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

/** The screen's own enter and exit, from the navigation host's AnimatedContent. */
val LocalScreenVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * Marks this element as the same thing on two screens, so moving between them morphs it from one place and size
 * to the other instead of fading. Elements with the same [key] pair up; one without a partner fades with its screen.
 */
@Composable
@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.sharedBetweenScreens(key: String): Modifier {
    val transitionScope = LocalSharedTransitionScope.current ?: return this
    val visibilityScope = LocalScreenVisibilityScope.current ?: return this

    return with(transitionScope) {
        this@sharedBetweenScreens.sharedElement(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = visibilityScope,
        )
    }
}

/** The key that pairs a title's backdrop across screens. */
fun backdropKey(url: String) = "backdrop-$url"

/** The key that pairs a title's name across screens. */
fun titleKey(title: TitleSummary) = "title-${title.type}-${title.tmdbId}"
