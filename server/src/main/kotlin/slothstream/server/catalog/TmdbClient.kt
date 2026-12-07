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
    suspend fun trending(): TmdbPage = http.get("trending/all/week").body()

    suspend fun search(query: String): TmdbPage = http.get("search/multi") { parameter("query", query) }.body()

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

@Serializable
data class TmdbPage(val results: List<TmdbResult>)

/** One /trending or /search/multi result. Movies use title and release_date; shows use name and first_air_date. */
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
