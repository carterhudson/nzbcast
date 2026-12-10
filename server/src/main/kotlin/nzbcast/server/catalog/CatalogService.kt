package nzbcast.server.catalog

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import nzbcast.server.Outcome
import nzbcast.server.library.MyListStore
import nzbcast.server.library.UnavailableStore
import nzbcast.server.library.ProgressStore
import nzbcast.shared.EpisodeSummary
import nzbcast.shared.HomeFeed
import nzbcast.shared.HomeRow
import nzbcast.shared.SeriesWatchedChange
import nzbcast.shared.MediaType
import nzbcast.shared.PlayTarget
import nzbcast.shared.Ratings
import kotlin.math.roundToInt
import nzbcast.shared.SeasonSummary
import nzbcast.shared.TitleDetail
import nzbcast.shared.TitleSummary

/** omdb is null when no OMDb key is configured; titles then have no scores. */
class CatalogService(
    private val tmdb: TmdbClient,
    private val omdb: OmdbClient?,
    private val progress: ProgressStore,
    private val myList: MyListStore,
    private val unavailable: UnavailableStore,
) {
    suspend fun home(): Outcome<HomeFeed> = tmdbCall {
        coroutineScope {
            val movies = async { tmdb.trendingMovies().toSummaries(MediaType.MOVIE) }
            val shows = async { tmdb.trendingShows().toSummaries(MediaType.SHOW) }
            val anime = async { tmdb.popularAnime().toSummaries(MediaType.SHOW) }
            val continueWatching = progress.continueWatching().map { async { it.withProgress() } }
            HomeFeed(
                // The user's own rows lead, and only when they have something in them.
                rows = listOf(
                    HomeRow(label = HomeRow.CONTINUE_WATCHING, titles = continueWatching.awaitAll()),
                    HomeRow(label = "My List", titles = myList.all()),
                    HomeRow(label = "Trending movies", titles = movies.await()),
                    HomeRow(label = "Trending TV", titles = shows.await()),
                    HomeRow(label = "Popular anime", titles = anime.await()),
                ).filter { it.titles.isNotEmpty() },
            )
        }
    }

    /**
     * Adds where the viewer is and a wide picture: the episode's still and name for a show, the backdrop for a movie.
     * The title as it was if TMDB cannot be reached.
     */
    private suspend fun TitleSummary.withProgress(): TitleSummary = try {
        val detail = when (type) {
            MediaType.MOVIE -> tmdb.movie(tmdbId)
            MediaType.SHOW -> tmdb.show(tmdbId)
        }.toTitleDetail(
            type = type,
            ratings = NO_RATINGS,
        )
        val resume = this@CatalogService.progress.resumePoint(
            type = type,
            tmdbId = tmdbId,
            seasons = detail.seasons,
        )
        val episode = (resume?.target as? PlayTarget.Episode)?.let { target ->
            tmdb.season(
                showId = tmdbId,
                season = target.season,
            ).episodes.map { it.toEpisodeSummary() }.firstOrNull { it.number == target.episode }
        }
        copy(
            backdropUrl = episode?.stillUrl ?: detail.backdropUrl,
            progress = resume?.toWatchProgress()?.copy(episodeName = episode?.name?.takeIf { it.isNotBlank() }),
        )
    } catch (exception: CancellationException) {
        throw exception
    } catch (_: Exception) {
        this
    }

    suspend fun search(query: String): Outcome<List<TitleSummary>> = tmdbCall { tmdb.search(query).toSummaries() }

    suspend fun episodes(
        showId: Int,
        season: Int,
    ): Outcome<List<EpisodeSummary>> = tmdbCall {
        tmdb.season(
            showId = showId,
            season = season,
        ).episodes.map { it.toEpisodeSummary() }.withWatchedFractions(
            progress.episodeFractions(
                showId = showId,
                season = season,
            ),
        ).withUnavailable(
            unavailable.unavailableEpisodes(
                showId = showId,
                season = season,
            ),
        )
    }

    suspend fun detail(
        type: MediaType,
        tmdbId: Int,
    ): Outcome<TitleDetail> = tmdbCall {
        val detail = when (type) {
            MediaType.MOVIE -> tmdb.movie(tmdbId)
            MediaType.SHOW -> tmdb.show(tmdbId)
        }
        val imdbId = detail.externalIds?.imdbId
        val titleDetail = detail.toTitleDetail(
            type = type,
            ratings = imdbId?.let { omdb?.ratings(it) } ?: NO_RATINGS,
        )
        val watchedCounts = if (type == MediaType.SHOW) progress.watchedEpisodeCounts(tmdbId) else emptyMap()
        val seasons = titleDetail.seasons.map { it.copy(watchedEpisodeCount = watchedCounts[it.number] ?: 0) }
        titleDetail.copy(
            seasons = seasons,
            inMyList = myList.contains(
                type = type,
                tmdbId = tmdbId,
            ),
            resume = progress.resumePoint(
                type = type,
                tmdbId = tmdbId,
                seasons = titleDetail.seasons,
            ),
            unavailable = type == MediaType.MOVIE && unavailable.isMovieUnavailable(tmdbId),
            watched = when (type) {
                MediaType.MOVIE -> progress.isMovieWatched(tmdbId)
                MediaType.SHOW -> seasons.regular().let { regular ->
                    regular.isNotEmpty() && regular.all { it.watchedEpisodeCount >= it.episodeCount }
                }
            },
        )
    }

    /** Marks a season, or every regular season, of a show watched or unwatched. */
    suspend fun setSeriesWatched(change: SeriesWatchedChange): Outcome<Unit> = tmdbCall {
        val seasons = tmdb.show(change.title.tmdbId).toTitleDetail(
            type = MediaType.SHOW,
            ratings = NO_RATINGS,
        ).seasons
        progress.setSeasonsWatched(
            title = change.title,
            seasons = change.season?.let { number -> seasons.filter { it.number == number } } ?: seasons.regular(),
            watched = change.watched,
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
private const val LOGO_BASE_URL = "https://image.tmdb.org/t/p/original" // logos are small files, and shown large
private const val STILL_BASE_URL = "https://image.tmdb.org/t/p/w300"

private fun List<EpisodeSummary>.withUnavailable(numbers: Set<Int>) =
    map { it.copy(unavailable = it.number in numbers) }

internal fun TmdbEpisode.toEpisodeSummary() = EpisodeSummary(
    season = seasonNumber,
    number = episodeNumber,
    name = name,
    overview = overview,
    stillUrl = stillPath?.let { "$STILL_BASE_URL$it" },
    airDate = airDate,
    runtimeMinutes = runtime,
)

/** Drops people and anything without a name; TMDB's multi endpoints mix them in. */
internal fun TmdbPage.toSummaries(endpointType: MediaType? = null): List<TitleSummary> = results.mapNotNull { result ->
    val type = when (result.mediaType) {
        "movie" -> MediaType.MOVIE
        "tv" -> MediaType.SHOW
        null -> endpointType ?: return@mapNotNull null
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

private const val MIN_TMDB_VOTES = 50

/** One row's worth. */
private const val MAX_SIMILAR = 20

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
    anime = isAnime,
    backdropUrl = backdropPath?.let { "$BACKDROP_BASE_URL$it" },
    logoUrl = images?.logoPath()?.let { "$LOGO_BASE_URL$it" },
    imdbId = externalIds?.imdbId,
    // A handful of votes says little, so TMDB's score shows only past that.
    ratings = ratings.copy(tmdbPercent = if (voteCount >= MIN_TMDB_VOTES) (voteAverage * 10).roundToInt() else null),
    // Season 0 is TMDB's "Specials"; list it last rather than first.
    similar = recommendations
        ?.toSummaries(endpointType = type)
        .orEmpty()
        .take(MAX_SIMILAR),
    seasons = seasons.sortedBy { if (it.seasonNumber == 0) Int.MAX_VALUE else it.seasonNumber }
        .map {
            SeasonSummary(
                number = it.seasonNumber,
                name = it.name,
                episodeCount = it.episodeCount,
            )
        },
)

private fun List<EpisodeSummary>.withWatchedFractions(fractions: Map<Int, Double>) =
    map { episode -> fractions[episode.number]?.let { episode.copy(watchedFraction = it) } ?: episode }

/** Seasons other than TMDB's "Specials" (season 0), with at least one episode. */
private fun List<SeasonSummary>.regular() = filter { it.number > 0 && it.episodeCount > 0 }
