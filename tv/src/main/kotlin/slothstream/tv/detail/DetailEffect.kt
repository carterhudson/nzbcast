package slothstream.tv.detail

import slothstream.tv.player.PlayerLanguages
import slothstream.shared.PlayTarget
import slothstream.tv.player.StartPosition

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
}
