package slothstream.shared

import kotlinx.serialization.Serializable

@Serializable
data class TitleDetail(
    val summary: TitleSummary,
    val overview: String,
    val runtimeMinutes: Int?,
    val genres: List<String>,
    val backdropUrl: String?,
    val imdbId: String?,
    val ratings: Ratings,
    val seasons: List<SeasonSummary>,
    val inMyList: Boolean = false,
    val resume: ResumePoint? = null,
    /** Movies only; episodes carry their own watchedFraction. */
    val watched: Boolean = false,
)
