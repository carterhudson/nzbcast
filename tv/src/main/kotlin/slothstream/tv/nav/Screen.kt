package slothstream.tv.nav

import slothstream.shared.PlayTarget
import slothstream.shared.TitleSummary
import slothstream.tv.pairing.BluetoothDevice

sealed interface Screen {
    /** A top-level section, reached from the side menu, which shows beside it. */
    val isSection: Boolean
        get() = this == Home || this == Search || this == Games || this == Settings

    /** Identifies the screen's saved state; a detail screen per title. */
    val stateKey: String
        get() = when (this) {
            Games -> "games"
            Home -> "home"
            Search -> "search"
            is Detail -> "detail-${title.type}-${title.tmdbId}"
            is Sources -> "sources-$target"
            Pairing -> "pairing"
            Settings -> "settings"
            is ForgetController -> "forget-${device.address}"
        }

    /** The apps the paired gaming PC offers; each streams through Moonlight. */
    data object Games : Screen

    data object Home : Screen

    data object Search : Screen

    data object Pairing : Screen

    data object Settings : Screen

    /** Asks before unpairing [device]; opened from Settings. */
    data class ForgetController(val device: BluetoothDevice) : Screen

    data class Detail(val title: TitleSummary) : Screen

    /** The releases of [target], opened from [title]'s detail page; [label] names what they are of. */
    data class Sources(
        val title: TitleSummary,
        val target: PlayTarget,
        val label: String,
    ) : Screen
}
