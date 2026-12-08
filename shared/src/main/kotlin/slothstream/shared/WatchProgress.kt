package slothstream.shared

import kotlinx.serialization.Serializable

/** How far into a title the viewer is, as a Continue watching card shows it. */
@Serializable
data class WatchProgress(
    /** `S1 E2` for a show's episode; null for a movie. */
    val episode: String?,
    /** The episode's title; null for a movie, or when TMDB has none. */
    val episodeName: String? = null,
    /** Share of the episode or movie watched; 0 for a show's next, unstarted episode. */
    val fraction: Float,
    /** Null when the length is unknown or nothing has been watched yet. */
    val minutesLeft: Int?,
)
