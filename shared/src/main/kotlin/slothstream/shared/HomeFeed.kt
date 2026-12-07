package slothstream.shared

import kotlinx.serialization.Serializable

@Serializable
data class HomeFeed(val rows: List<HomeRow>)
