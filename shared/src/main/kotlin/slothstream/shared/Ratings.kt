package slothstream.shared

import kotlinx.serialization.Serializable

@Serializable
data class Ratings(
    val rottenTomatoesPercent: Int?,
    val imdbRating: Double?,
)
