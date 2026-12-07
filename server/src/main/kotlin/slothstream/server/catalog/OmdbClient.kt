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
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import slothstream.shared.Ratings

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

    /** Never fails the caller: missing or unreachable scores come back as nulls. */
    suspend fun ratings(imdbId: String): Ratings = try {
        val response: OmdbResponse = http.get("https://www.omdbapi.com/") {
            parameter("i", imdbId)
            parameter("apikey", apiKey)
        }.body()
        response.toRatings()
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

@Serializable
data class OmdbResponse(
    @SerialName("Ratings") val ratings: List<OmdbRating> = emptyList(),
    val imdbRating: String? = null,
)

@Serializable
data class OmdbRating(
    @SerialName("Source") val source: String,
    @SerialName("Value") val value: String,
)

internal fun OmdbResponse.toRatings() = Ratings(
    rottenTomatoesPercent = ratings.firstOrNull { it.source == "Rotten Tomatoes" }
        ?.value?.removeSuffix("%")?.toIntOrNull(),
    imdbRating = imdbRating?.toDoubleOrNull(), // "N/A" when unrated
)
