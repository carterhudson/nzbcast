package nzbcast.tv.detail

import nzbcast.tv.player.PlayerLanguages
import nzbcast.shared.PlayTarget
import nzbcast.tv.player.StartPosition

sealed interface DetailEffect {
    /** Play [streamUrl] from [start]; report the stop position for [target] and [sourceId] through onPlaybackEnded. */
    data class StartPlayer(
        val streamUrl: String,
        val title: String,
        val target: PlayTarget,
        val sourceId: String,
        val start: StartPosition,
        val anime: Boolean,
        val languages: PlayerLanguages,
        /** Offers Next episode in the player's controls. */
        val hasNextEpisode: Boolean,
    ) : DetailEffect

    /** Open the release chooser for [target], with [note] saying why at its top. */
    data class OpenSources(
        val target: PlayTarget,
        val label: String,
        val note: String?,
    ) : DetailEffect
}
