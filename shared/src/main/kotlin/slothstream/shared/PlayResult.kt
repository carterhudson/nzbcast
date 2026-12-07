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
        /** The chosen language's track codes, for mpv's alang and slang. */
        val languageCodes: List<String> = listOf("en", "eng"),
    ) : PlayResult

    @Serializable
    @SerialName("failed")
    data class Failed(
        val reason: String,
        val tried: List<String>,
    ) : PlayResult
}
