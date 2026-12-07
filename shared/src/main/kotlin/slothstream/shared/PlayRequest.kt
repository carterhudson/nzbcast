package slothstream.shared

import kotlinx.serialization.Serializable

/** sourceId null: start from the best-ranked source and fall back through the rest. */
@Serializable
data class PlayRequest(
    val target: PlayTarget,
    val sourceId: String? = null,
)
