package slothstream.shared

import kotlinx.serialization.Serializable

@Serializable
enum class MediaType { MOVIE, SHOW }

@Serializable
data class TitleSummary(
    val tmdbId: Int,
    val type: MediaType,
    val name: String,
    val year: Int?,
    val posterUrl: String?,
)

@Serializable
data class HomeFeed(val rows: List<HomeRow>)

@Serializable
data class HomeRow(
    val label: String,
    val titles: List<TitleSummary>,
)

@Serializable
data class Ratings(
    val rottenTomatoesPercent: Int?,
    val imdbRating: Double?,
)

@Serializable
data class SeasonSummary(
    val number: Int,
    val name: String,
    val episodeCount: Int,
)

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
)

@Serializable
data class EpisodeSummary(
    val season: Int,
    val number: Int,
    val name: String,
    val overview: String,
    val stillUrl: String?,
    val airDate: String?,
    val runtimeMinutes: Int?,
)
