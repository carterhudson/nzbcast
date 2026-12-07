package slothstream.shared

import kotlinx.serialization.Serializable

/** What Continue plays: a partly watched item from its position, or a show's next episode from the start. */
@Serializable
data class ResumePoint(
    val target: PlayTarget,
    val positionSeconds: Double,
)
