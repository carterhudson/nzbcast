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
    /** A finished movie, or a show with every regular-season episode watched. */
    val watched: Boolean = false,
    /** Japanese animation: plays with Japanese audio and English subtitles. */
    val anime: Boolean = false,
    /** "More like this": TMDB's recommendations for the title. */
    val similar: List<TitleSummary> = emptyList(),
)
