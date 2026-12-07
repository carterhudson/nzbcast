package slothstream.server.catalog

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import slothstream.server.Outcome
import slothstream.shared.HomeFeed
import slothstream.shared.MediaType
import slothstream.shared.TitleSummary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class CatalogServiceTest {
    private fun service(
        status: HttpStatusCode = HttpStatusCode.OK,
        body: String,
    ) = CatalogService(
        omdb = null,
        tmdb = TmdbClient(
            TmdbClient.httpClient(
                readToken = "token",
                engine = MockEngine {
                    respond(
                        content = body,
                        status = status,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                },
            ),
        ),
    )

    @Test
    fun trendingMapsMoviesAndShowsAndDropsPeople() = runTest {
        val body = """
            {"page":1,"results":[
              {"id":1,"media_type":"movie","title":"Dune","release_date":"2021-09-15","poster_path":"/dune.jpg"},
              {"id":2,"media_type":"tv","name":"Severance","first_air_date":"2022-02-17","poster_path":null},
              {"id":3,"media_type":"person","name":"Someone"}
            ]}
        """.trimIndent()

        val outcome = service(body = body).home()

        assertEquals(
            expected = Outcome.Ok(
                HomeFeed(
                    trending = listOf(
                        TitleSummary(
                            tmdbId = 1,
                            type = MediaType.MOVIE,
                            name = "Dune",
                            year = 2021,
                            posterUrl = "https://image.tmdb.org/t/p/w342/dune.jpg",
                        ),
                        TitleSummary(
                            tmdbId = 2,
                            type = MediaType.SHOW,
                            name = "Severance",
                            year = 2022,
                            posterUrl = null,
                        ),
                    ),
                ),
            ),
            actual = outcome,
        )
    }

    @Test
    fun upstreamErrorBecomesUnavailable() = runTest {
        val outcome = service(
            status = HttpStatusCode.Unauthorized,
            body = """{"status_message":"Invalid API key"}""",
        ).home()

        assertIs<Outcome.Unavailable>(outcome)
    }

    @Test
    fun omdbRatingsParseRottenTomatoesAndIgnoreUnrated() {
        val response = OmdbResponse(
            ratings = listOf(
                OmdbRating(source = "Internet Movie Database", value = "8.0/10"),
                OmdbRating(source = "Rotten Tomatoes", value = "93%"),
            ),
            imdbRating = "N/A",
        )

        assertEquals(
            expected = slothstream.shared.Ratings(
                rottenTomatoesPercent = 93,
                imdbRating = null,
            ),
            actual = response.toRatings(),
        )
    }
}
