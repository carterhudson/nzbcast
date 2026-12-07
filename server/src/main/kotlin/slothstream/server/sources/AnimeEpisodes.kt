package slothstream.server.sources

import slothstream.server.catalog.TmdbDetail

/** S01E08, and S22E1100 where the episode is already absolute. */
private val SEASON_EPISODE = Regex("""(?i)\bS(\d{1,2})E(\d{1,4})\b""")

/** A fansub's " - 1100" or "-1100", ahead of a space, bracket, version or the end ("- 08v2 [1080p]"). */
private val DASH_NUMBER = Regex("""-\s?(\d{2,4})(?:v\d)?(?=[\s\[(]|$)""")

/** Several episodes in one release, which plays as one video: "Batch", "01-12", "01 ~ 12". */
private val EPISODE_RANGE = Regex("""(?i)\bbatch\b|\b\d{2,4}\s?[-~]\s?\d{2,4}\b""")

/** The episode's number counted from the first, across TMDB's regular seasons. */
internal fun TmdbDetail.absoluteEpisode(
    season: Int,
    episode: Int,
): Int = seasons
    .filter { it.seasonNumber in 1 until season }
    .sumOf { it.episodeCount } + episode

/** Whether a release title names this one episode, by season and episode or by its absolute number. */
internal fun namesEpisode(
    title: String,
    season: Int,
    episode: Int,
    absolute: Int,
): Boolean {
    if (EPISODE_RANGE.containsMatchIn(title)) return false

    val seasonal = SEASON_EPISODE.findAll(title).any { match ->
        val (releaseSeason, releaseEpisode) = match.destructured
        val number = releaseEpisode.toInt()
        number == absolute || (releaseSeason.toInt() == season && number == episode)
    }
    return seasonal || DASH_NUMBER.findAll(title).any { it.groupValues[1].toInt() == absolute }
}
