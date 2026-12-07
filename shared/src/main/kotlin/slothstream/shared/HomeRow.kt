package slothstream.shared

import kotlinx.serialization.Serializable

@Serializable
data class HomeRow(
    val label: String,
    val titles: List<TitleSummary>,
)
