package slothstream.shared

import kotlinx.serialization.Serializable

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
