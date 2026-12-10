package nzbcast.shared

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Why nothing played. The TV words it; the server only says what happened. */
@Serializable
sealed interface PlayFailure {
    /** The indexers list no releases for it. */
    @Serializable
    @SerialName("no-releases")
    data object NoReleases : PlayFailure

    /**
     * Every release tried, now or on an earlier attempt, is gone from Usenet or packed so it cannot stream. [left]
     * releases have not been tried yet; trying again tries those.
     */
    @Serializable
    @SerialName("nothing-plays")
    data class NothingPlays(
        val dead: Int,
        val left: Int,
    ) : PlayFailure

    /**
     * A service could not be reached, which says nothing about the releases; trying again may work. The technical
     * reason goes to the server's log, not to the viewer.
     */
    @Serializable
    @SerialName("unreachable")
    data class Unreachable(val service: String) : PlayFailure
}
