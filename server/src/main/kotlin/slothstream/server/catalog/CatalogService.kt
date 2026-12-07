package slothstream.server.catalog

import kotlinx.coroutines.CancellationException
import slothstream.server.Outcome
import slothstream.shared.HomeFeed
import slothstream.shared.MediaType
import slothstream.shared.TitleSummary

class CatalogService(private val tmdb: TmdbClient) {
    suspend fun home(): Outcome<HomeFeed> = tmdbCall { HomeFeed(trending = tmdb.trending().toSummaries()) }

    suspend fun search(query: String): Outcome<List<TitleSummary>> = tmdbCall { tmdb.search(query).toSummaries() }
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
