package slothstream.tv.detail

import slothstream.shared.PlayTarget

/** Finding and Failed name their target, so the status shows on that episode's card (or the movie's buttons). */
sealed interface PlayStatus {
    data object Idle : PlayStatus

    data class Finding(val target: PlayTarget) : PlayStatus

    data class Failed(
        val target: PlayTarget,
        val message: String,
    ) : PlayStatus
}
