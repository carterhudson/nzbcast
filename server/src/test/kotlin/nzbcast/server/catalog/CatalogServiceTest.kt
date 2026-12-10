package nzbcast.server.catalog

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import nzbcast.server.Outcome
import nzbcast.shared.HomeFeed
import nzbcast.shared.MediaType
import nzbcast.shared.TitleSummary
import nzbcast.server.library.LibraryDatabase
import nzbcast.server.library.MyListStore
import nzbcast.server.library.UnavailableStore
import nzbcast.server.library.ProgressStore
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class CatalogServiceTest {
    private fun service(
        status: HttpStatusCode = HttpStatusCode.OK,
        body: String,
    ): CatalogService {
        val database = LibraryDatabase.open(createTempDirectory().resolve("library.db"))

        return CatalogService(
            omdb = null,
            progress = ProgressStore(database),
            myList = MyListStore(database),
            unavailable = UnavailableStore(database),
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
    }

    @Test
    fun `home rows type results by endpoint`() = runTest {
        // Typed endpoints (trending/movie, discover/tv) omit media_type; every row gets this body.
        val body = """
            {"page":1,"results":[
              {"id":1,"title":"Dune","release_date":"2021-09-15","poster_path":"/dune.jpg"}
            ]}
        """.trimIndent()

        val feed = assertIs<Outcome.Ok<HomeFeed>>(service(body = body).home()).value

        assertEquals(
            expected = listOf("Trending movies" to MediaType.MOVIE, "Trending TV" to MediaType.SHOW, "Popular anime" to MediaType.SHOW),
            actual = feed.rows.map { it.label to it.titles.single().type },
        )
        assertEquals(
            expected = TitleSummary(
                tmdbId = 1,
                type = MediaType.MOVIE,
                name = "Dune",
                year = 2021,
                posterUrl = "https://image.tmdb.org/t/p/w342/dune.jpg",
            ),
            actual = feed.rows.first().titles.single(),
        )
    }

    @Test
    fun `search keeps movies and shows and drops people`() = runTest {
        val body = """
            {"page":1,"results":[
              {"id":1,"media_type":"movie","title":"Dune"},
              {"id":2,"media_type":"tv","name":"Severance"},
              {"id":3,"media_type":"person","name":"Someone"}
            ]}
        """.trimIndent()

        val titles = assertIs<Outcome.Ok<List<TitleSummary>>>(service(body = body).search("x")).value

        assertEquals(
            expected = listOf(MediaType.MOVIE, MediaType.SHOW),
            actual = titles.map { it.type },
        )
    }

    @Test
    fun `upstream error becomes unavailable`() = runTest {
        val outcome = service(
            status = HttpStatusCode.Unauthorized,
            body = """{"status_message":"Invalid API key"}""",
        ).home()

        assertIs<Outcome.Unavailable>(outcome)
    }

    @Test
    fun `OMDb ratings parse Rotten Tomatoes and ignore unrated`() {
        val response = OmdbResponse(
            ratings = listOf(
                OmdbRating(source = "Internet Movie Database", value = "8.0/10"),
                OmdbRating(source = "Rotten Tomatoes", value = "93%"),
            ),
            imdbRating = "N/A",
        )

        assertEquals(
            expected = nzbcast.shared.Ratings(
                rottenTomatoesPercent = 93,
                imdbRating = null,
            ),
            actual = response.toRatings(),
        )
    }
}
