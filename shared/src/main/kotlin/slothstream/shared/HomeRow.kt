package slothstream.shared

import kotlinx.serialization.Serializable

@Serializable
data class HomeRow(
    val label: String,
    val titles: List<TitleSummary>,
) {
    companion object {
        /** The row Triangle removes titles from. */
        const val CONTINUE_WATCHING = "Continue watching"
    }
}
