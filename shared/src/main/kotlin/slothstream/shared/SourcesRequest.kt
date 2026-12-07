package slothstream.shared

import kotlinx.serialization.Serializable

@Serializable
data class SourcesRequest(val target: PlayTarget)
