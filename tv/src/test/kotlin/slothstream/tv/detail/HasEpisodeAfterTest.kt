package slothstream.tv.detail

import slothstream.shared.MediaType
import slothstream.shared.PlayTarget
import slothstream.shared.Ratings
import slothstream.shared.SeasonSummary
import slothstream.shared.TitleDetail
import slothstream.shared.TitleSummary
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HasEpisodeAfterTest {
    private val show = TitleDetail(
        summary = TitleSummary(
            tmdbId = 1,
            type = MediaType.SHOW,
            name = "Show",
            year = 2024,
            posterUrl = null,
        ),
        overview = "",
        runtimeMinutes = null,
        genres = emptyList(),
        backdropUrl = null,
        imdbId = null,
        ratings = Ratings(
            rottenTomatoesPercent = null,
            imdbRating = null,
        ),
        seasons = listOf(
            SeasonSummary(number = 1, name = "Season 1", episodeCount = 10),
            SeasonSummary(number = 2, name = "Season 2", episodeCount = 8),
            // Announced, no episodes yet.
            SeasonSummary(number = 3, name = "Season 3", episodeCount = 0),
        ),
    )

    private fun episode(season: Int, number: Int) = PlayTarget.Episode(tmdbId = 1, season = season, episode = number)

    @Test
    fun nextInSeasonOrLaterSeason() {
        assertTrue(show.hasEpisodeAfter(episode(1, 3)))
        assertTrue(show.hasEpisodeAfter(episode(1, 10)))
    }

    @Test
    fun lastAiredEpisodeHasNone() {
        assertFalse(show.hasEpisodeAfter(episode(2, 8)))
    }
}
