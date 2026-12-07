package slothstream.tv.nav

import slothstream.shared.PlayTarget
import slothstream.shared.TitleSummary

sealed interface Screen {
    /** Identifies the screen's saved state; a detail screen per title. */
    val stateKey: String
        get() = when (this) {
            Launcher -> "launcher"
            Home -> "home"
            Search -> "search"
            is Detail -> "detail-${title.type}-${title.tmdbId}"
            is Sources -> "sources-$target"
            Pairing -> "pairing"
            Settings -> "settings"
        }

    /** The first screen: Movies & TV (Home) or Games (Moonlight). */
    data object Launcher : Screen

    data object Home : Screen

    data object Search : Screen

    data object Pairing : Screen

    data object Settings : Screen

    data class Detail(val title: TitleSummary) : Screen

    /** The releases of [target], opened from [title]'s detail page; [label] names what they are of. */
    data class Sources(
        val title: TitleSummary,
        val target: PlayTarget,
        val label: String,
    ) : Screen
}
