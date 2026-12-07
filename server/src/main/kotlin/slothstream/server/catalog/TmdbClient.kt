package slothstream.server.catalog

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

class TmdbClient(private val http: HttpClient) {
    suspend fun trendingMovies(): TmdbPage = http.get("trending/movie/week").body()

    suspend fun trendingShows(): TmdbPage = http.get("trending/tv/week").body()

    /** Popular Japanese animated series, TMDB's closest thing to an anime category. */
    suspend fun popularAnime(): TmdbPage = http.get("discover/tv") {
        parameter("with_genres", ANIMATION_GENRE_ID)
        parameter("with_original_language", "ja")
        parameter("sort_by", "popularity.desc")
    }.body()

    suspend fun search(query: String): TmdbPage = http.get("search/multi") { parameter("query", query) }.body()

    suspend fun movie(id: Int): TmdbDetail = http.get("movie/$id") { parameter("append_to_response", "external_ids") }.body()

    suspend fun season(
        showId: Int,
        season: Int,
    ): TmdbSeasonDetail = http.get("tv/$showId/season/$season").body()

    suspend fun show(id: Int): TmdbDetail = http.get("tv/$id") { parameter("append_to_response", "external_ids") }.body()

    companion object {
        fun httpClient(
            readToken: String,
            engine: HttpClientEngine = CIO.create(),
        ) = HttpClient(engine) {
            expectSuccess = true
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            defaultRequest {
                url("https://api.themoviedb.org/3/")
                bearerAuth(readToken)
            }
        }
    }
}

private const val ANIMATION_GENRE_ID = 16

@Serializable
data class TmdbPage(val results: List<TmdbResult>)

/** One /trending, /discover or /search/multi result; only multi endpoints set media_type. Movies use title and release_date; shows use name and first_air_date. */
@Serializable
data class TmdbResult(
    val id: Int,
    @SerialName("media_type") val mediaType: String? = null,
    val title: String? = null,
    val name: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
)

/** /movie/{id} or /tv/{id} with external_ids appended. Fields a type lacks stay null or empty. */
@Serializable
data class TmdbDetail(
    val id: Int,
    val title: String? = null,
    val name: String? = null,
    val overview: String = "",
    val runtime: Int? = null,
    @SerialName("episode_run_time") val episodeRunTime: List<Int> = emptyList(),
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    val genres: List<TmdbGenre> = emptyList(),
    val seasons: List<TmdbSeason> = emptyList(),
    @SerialName("external_ids") val externalIds: TmdbExternalIds? = null,
)

@Serializable
data class TmdbGenre(val name: String)

@Serializable
data class TmdbSeason(
    @SerialName("season_number") val seasonNumber: Int,
    val name: String,
    @SerialName("episode_count") val episodeCount: Int = 0,
)

@Serializable
data class TmdbExternalIds(
    @SerialName("imdb_id") val imdbId: String? = null,
    @SerialName("tvdb_id") val tvdbId: Int? = null,
)

@Serializable
data class TmdbSeasonDetail(val episodes: List<TmdbEpisode> = emptyList())

@Serializable
data class TmdbEpisode(
    @SerialName("season_number") val seasonNumber: Int,
    @SerialName("episode_number") val episodeNumber: Int,
    val name: String = "",
    val overview: String = "",
    @SerialName("still_path") val stillPath: String? = null,
    @SerialName("air_date") val airDate: String? = null,
    val runtime: Int? = null,
)
