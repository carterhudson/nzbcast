package slothstream.tv.detail

import slothstream.shared.PlayTarget
import slothstream.shared.TitleDetail

/** The episode after [episode]: the next in its season, else the first of the next season with episodes. */
internal fun TitleDetail.episodeAfter(episode: PlayTarget.Episode): PlayTarget.Episode? {
    val season = seasons.firstOrNull { it.number == episode.season }
    if (season != null && episode.episode < season.episodeCount) return episode.copy(episode = episode.episode + 1)
    val nextSeason = seasons.filter { it.number > episode.season && it.episodeCount > 0 }.minByOrNull { it.number }
    return nextSeason?.let { episode.copy(season = it.number, episode = 1) }
}

/** True when the show has an episode after [episode]. */
internal fun TitleDetail.hasEpisodeAfter(episode: PlayTarget.Episode): Boolean = episodeAfter(episode) != null
