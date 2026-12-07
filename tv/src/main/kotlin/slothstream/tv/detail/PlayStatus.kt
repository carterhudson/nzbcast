package slothstream.tv.detail

sealed interface PlayStatus {
    data object Idle : PlayStatus

    data object Finding : PlayStatus

    data class Failed(val message: String) : PlayStatus
}
