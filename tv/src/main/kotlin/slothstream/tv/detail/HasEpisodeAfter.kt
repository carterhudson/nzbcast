package slothstream.tv.detail

import slothstream.shared.PlayTarget
import slothstream.shared.TitleDetail

/** True when the show has an episode after [episode]: later in its season, or in a later season with episodes. */
internal fun TitleDetail.hasEpisodeAfter(episode: PlayTarget.Episode): Boolean {
    val season = seasons.firstOrNull { it.number == episode.season }
    if (season != null && episode.episode < season.episodeCount) return true
    return seasons.any { it.number > episode.season && it.episodeCount > 0 }
}
