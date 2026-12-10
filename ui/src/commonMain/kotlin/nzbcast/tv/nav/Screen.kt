package nzbcast.tv.nav

import nzbcast.shared.PlayTarget
import nzbcast.shared.TitleSummary
import nzbcast.tv.pairing.BluetoothDevice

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

    /** [autoplay]: start playing where the viewer left off as soon as the page has loaded (Continue watching). */
    data class Detail(
        val title: TitleSummary,
        val autoplay: Boolean = false,
    ) : Screen

    /** The releases of [target], opened from [title]'s detail page; [label] names what they are of. */
    data class Sources(
        val title: TitleSummary,
        val target: PlayTarget,
        val label: String,
        /** Why it opened, when nothing played. */
        val note: String? = null,
    ) : Screen
}
