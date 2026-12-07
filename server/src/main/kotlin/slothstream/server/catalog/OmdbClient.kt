package slothstream.server.catalog

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import slothstream.shared.Ratings
import java.util.concurrent.ConcurrentHashMap

/** Rotten Tomatoes and IMDb scores by IMDb id. OMDb only takes its key as a query parameter. */
class OmdbClient(
    private val apiKey: String,
    engine: HttpClientEngine = CIO.create(),
) {
    private val http = HttpClient(engine) {
        expectSuccess = true
        // OMDb answers JSON with a text/html content type on some errors; parse regardless.
        install(ContentNegotiation) {
            json(
                json = Json { ignoreUnknownKeys = true },
                contentType = io.ktor.http.ContentType.Any,
            )
        }
    }

    // ponytail: in memory for the server's life. The TV asks on every focused poster, and the free key allows
    // 1,000 calls a day; persist it if restarts make that a problem.
    private val cache = ConcurrentHashMap<String, Ratings>()

    /** Never fails the caller: missing or unreachable scores come back as nulls. Only answers are cached. */
    suspend fun ratings(imdbId: String): Ratings = cache[imdbId] ?: try {
        val response: OmdbResponse = http.get("https://www.omdbapi.com/") {
            parameter("i", imdbId)
            parameter("apikey", apiKey)
        }.body()
        response
            .toRatings()
            .also { cache[imdbId] = it }
    } catch (exception: CancellationException) {
        throw exception
    } catch (_: Exception) {
        NO_RATINGS
    }
}

val NO_RATINGS = Ratings(
    rottenTomatoesPercent = null,
    imdbRating = null,
)
