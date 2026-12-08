package slothstream.shared

import kotlinx.serialization.Serializable

/**
 * A search typed (or dictated) on a phone's remote page. [number] only grows, even across server restarts, so the
 * TV asks for the first one past the last it saw.
 */
@Serializable
data class RemoteQuery(
    val number: Long,
    val text: String,
)
