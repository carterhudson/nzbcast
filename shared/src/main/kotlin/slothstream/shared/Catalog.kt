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
data class HomeFeed(val trending: List<TitleSummary>)
