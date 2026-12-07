package slothstream.shared

import kotlinx.serialization.Serializable

/** Where playback of [target] stopped. [title] lets the server list the title without asking TMDB again. */
@Serializable
data class ProgressReport(
    val title: TitleSummary,
    val target: PlayTarget,
    val positionSeconds: Double,
    val durationSeconds: Double,
)
