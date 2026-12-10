package nzbcast.tv.player

import nzbcast.tv.ui.toFixed

/** Where mpv starts a file: a fixed time, or a share of the file's own length. */
sealed interface StartPosition {
    data class AtSeconds(val seconds: Double) : StartPosition

    /** [fraction] in 0..1; mpv works out the time from the file it opened. */
    data class AtFraction(val fraction: Double) : StartPosition

    /** The value for mpv's --start option. */
    fun mpvArgument(): String = when (this) {
        is AtSeconds -> seconds.toLong().toString()
        is AtFraction -> "${(fraction * 100).toFixed(3)}%"
    }
}
