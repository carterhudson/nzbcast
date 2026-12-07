package slothstream.shared

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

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
