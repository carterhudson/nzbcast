package slothstream.tv.detail

sealed interface DetailEffect {
    data class StartPlayer(
        val streamUrl: String,
        val title: String,
    ) : DetailEffect
}
