package slothstream.shared

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed interface PlayTarget {
    @Serializable
    @SerialName("movie")
    data class Movie(val tmdbId: Int) : PlayTarget

    @Serializable
    @SerialName("episode")
    data class Episode(
        val tmdbId: Int,
        val season: Int,
        val episode: Int,
    ) : PlayTarget
}

/** One release of a title on an indexer. resolution is the vertical pixel count read from the name. */
@Serializable
data class Source(
    val id: String,
    val releaseName: String,
    val sizeBytes: Long,
    val ageDays: Int?,
    val resolution: Int?,
    val previouslyFailed: Boolean,
)

@Serializable
data class SourcesRequest(val target: PlayTarget)

/** sourceId null: start from the best-ranked source and fall back through the rest. */
@Serializable
data class PlayRequest(
    val target: PlayTarget,
    val sourceId: String? = null,
)

@Serializable
sealed interface PlayResult {
    @Serializable
    @SerialName("started")
    data class Started(
        val streamUrl: String,
        val source: Source,
    ) : PlayResult

    @Serializable
    @SerialName("failed")
    data class Failed(
        val reason: String,
        val tried: List<String>,
    ) : PlayResult
}
