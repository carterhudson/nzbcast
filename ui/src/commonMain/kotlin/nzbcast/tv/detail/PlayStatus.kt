package nzbcast.tv.detail

import nzbcast.shared.PlayFailure
import nzbcast.shared.PlayTarget

/** Finding and Failed name their target, so the status shows on that episode's card (or the movie's buttons). */
sealed interface PlayStatus {
    /** What is being found or failed to play; null when idle. */
    val target: PlayTarget?

    data object Idle : PlayStatus {
        override val target: PlayTarget? = null
    }

    data class Finding(override val target: PlayTarget) : PlayStatus

    data class Failed(
        override val target: PlayTarget,
        val why: PlayFailure,
    ) : PlayStatus
}
