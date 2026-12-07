package slothstream.server.catalog

import kotlinx.serialization.Serializable

@Serializable
data class TmdbPage(val results: List<TmdbResult>)
