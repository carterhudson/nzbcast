package slothstream.shared

import kotlinx.serialization.Serializable

@Serializable
data class TitleSummary(
    val tmdbId: Int,
    val type: MediaType,
    val name: String,
    val year: Int?,
    val posterUrl: String?,
    /** Set only on Continue watching titles, which show as wide cards. */
    val backdropUrl: String? = null,
    /** Set only on Continue watching titles. */
    val progress: WatchProgress? = null,
)
