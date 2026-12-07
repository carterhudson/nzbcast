package slothstream.server.catalog

import kotlinx.coroutines.CancellationException
import slothstream.server.Outcome
import slothstream.shared.HomeFeed
import slothstream.shared.MediaType
import slothstream.shared.Ratings
import slothstream.shared.SeasonSummary
import slothstream.shared.TitleDetail
import slothstream.shared.TitleSummary

/** omdb is null when no OMDb key is configured; titles then have no scores. */
class CatalogService(
    private val tmdb: TmdbClient,
    private val omdb: OmdbClient?,
) {
    suspend fun home(): Outcome<HomeFeed> = tmdbCall { HomeFeed(trending = tmdb.trending().toSummaries()) }

    suspend fun search(query: String): Outcome<List<TitleSummary>> = tmdbCall { tmdb.search(query).toSummaries() }

    suspend fun detail(
        type: MediaType,
        tmdbId: Int,
    ): Outcome<TitleDetail> = tmdbCall {
        val detail = when (type) {
            MediaType.MOVIE -> tmdb.movie(tmdbId)
            MediaType.SHOW -> tmdb.show(tmdbId)
        }
        val imdbId = detail.externalIds?.imdbId
        detail.toTitleDetail(
            type = type,
            ratings = imdbId?.let { omdb?.ratings(it) } ?: NO_RATINGS,
        )
    }
}

private suspend fun <T> tmdbCall(block: suspend () -> T): Outcome<T> = try {
    Outcome.Ok(block())
} catch (exception: CancellationException) {
    throw exception
} catch (exception: Exception) {
    Outcome.Unavailable(
        service = "TMDB",
        reason = exception.message ?: exception::class.simpleName.orEmpty(),
    )
}

private const val POSTER_BASE_URL = "https://image.tmdb.org/t/p/w342"
private const val BACKDROP_BASE_URL = "https://image.tmdb.org/t/p/w1280"

/** Drops people and anything without a name; TMDB's multi endpoints mix them in. */
internal fun TmdbPage.toSummaries(): List<TitleSummary> = results.mapNotNull { result ->
    val type = when (result.mediaType) {
        "movie" -> MediaType.MOVIE
        "tv" -> MediaType.SHOW
        else -> return@mapNotNull null
    }
    TitleSummary(
        tmdbId = result.id,
        type = type,
        name = result.title ?: result.name ?: return@mapNotNull null,
        year = (result.releaseDate ?: result.firstAirDate)?.take(4)?.toIntOrNull(),
        posterUrl = result.posterPath?.let { "$POSTER_BASE_URL$it" },
    )
}

internal fun TmdbDetail.toTitleDetail(
    type: MediaType,
    ratings: Ratings,
) = TitleDetail(
    summary = TitleSummary(
        tmdbId = id,
        type = type,
        name = title ?: name.orEmpty(),
        year = (releaseDate ?: firstAirDate)?.take(4)?.toIntOrNull(),
        posterUrl = posterPath?.let { "$POSTER_BASE_URL$it" },
    ),
    overview = overview,
    runtimeMinutes = runtime ?: episodeRunTime.firstOrNull(),
    genres = genres.map { it.name },
    backdropUrl = backdropPath?.let { "$BACKDROP_BASE_URL$it" },
    imdbId = externalIds?.imdbId,
    ratings = ratings,
    // Season 0 is TMDB's "Specials"; list it last rather than first.
    seasons = seasons.sortedBy { if (it.seasonNumber == 0) Int.MAX_VALUE else it.seasonNumber }
        .map {
            SeasonSummary(
                number = it.seasonNumber,
                name = it.name,
                episodeCount = it.episodeCount,
            )
        },
)
