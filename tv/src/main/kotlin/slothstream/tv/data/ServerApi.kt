package slothstream.tv.data

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.timeout
import io.ktor.http.HttpStatusCode
import slothstream.shared.RemoteQuery
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.put
import io.ktor.client.request.delete
import slothstream.shared.ProgressReport
import slothstream.shared.Source
import slothstream.shared.SourcesRequest
import slothstream.shared.WatchedChange
import slothstream.shared.SeriesWatchedChange
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.client.statement.readRawBytes
import io.ktor.client.statement.bodyAsText
import java.net.Inet4Address
import java.net.NetworkInterface
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import org.jetbrains.skia.Image
import slothstream.shared.EpisodeSummary
import slothstream.shared.HomeFeed
import slothstream.shared.MediaType
import slothstream.shared.PlayRequest
import slothstream.shared.PlayResult
import slothstream.shared.PlayTarget
import slothstream.shared.TitleDetail
import slothstream.shared.TitleSummary
import java.util.concurrent.ConcurrentHashMap

/** The TV app's view of the SlothStream server. Runs on the same box, so localhost by default. */
class ServerApi(
    private val baseUrl: String = System.getenv("SLOTHSTREAM_SERVER") ?: "http://localhost:8700",
) {
    /** The settings form, for a phone on the LAN to open. */
    val settingsUrl: String
        get() = phoneUrl("/settings")

    /** The remote page, where a phone types or dictates a search for the TV. */
    val remoteUrl: String
        get() = phoneUrl("/remote")

    /** [path] on the server, addressed so a phone on the LAN can open it: localhost becomes this box's LAN address. */
    private fun phoneUrl(path: String): String {
        val lanAddress = NetworkInterface.networkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback && !it.isVirtual }
            .flatMap { it.inetAddresses.toList() }
            .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }
            ?.hostAddress
        return baseUrl.replace("localhost", lanAddress ?: "localhost") + path
    }

    /** False when the server is missing keys it needs, so Settings should open. */
    suspend fun isConfigured(): Boolean = http.get("/health").bodyAsText() == "ok"

    private val http = HttpClient(CIO) {
        expectSuccess = true
        install(ContentNegotiation) { json() }
        install(HttpTimeout) { requestTimeoutMillis = 8 * 60 * 1000 } // /play walks fallbacks server-side
        defaultRequest { url(baseUrl) }
    }

    suspend fun home(): HomeFeed = http.get("/home").body()

    /** The next search from the phone remote numbered past [after], or null if none came while the server waited. */
    suspend fun nextRemoteQuery(after: Long): RemoteQuery? {
        val response = http.get("/remote/query") {
            parameter("after", after)
            timeout { requestTimeoutMillis = 45_000 } // the server answers within 30 s
        }
        return if (response.status == HttpStatusCode.NoContent) null else response.body()
    }

    suspend fun search(query: String): List<TitleSummary> = http.get("/search") { parameter("q", query) }.body()

    suspend fun detail(title: TitleSummary): TitleDetail {
        val type = when (title.type) {
            MediaType.MOVIE -> "movie"
            MediaType.SHOW -> "show"
        }
        return http.get("/titles/$type/${title.tmdbId}").body()
    }

    suspend fun episodes(
        showId: Int,
        season: Int,
    ): List<EpisodeSummary> = http.get("/shows/$showId/seasons/$season").body()

    suspend fun sources(target: PlayTarget): List<Source> = http.post("/sources") {
        contentType(ContentType.Application.Json)
        setBody(SourcesRequest(target))
    }.body()

    /** [sourceId] plays exactly that release; otherwise [preferredSourceId] first, then the ranked list. */
    suspend fun play(
        target: PlayTarget,
        preferredSourceId: String?,
        sourceId: String? = null,
        failedSourceId: String? = null,
    ): PlayResult = http.post("/play") {
        contentType(ContentType.Application.Json)
        setBody(
            PlayRequest(
                target = target,
                sourceId = sourceId,
                preferredSourceId = preferredSourceId,
                failedSourceId = failedSourceId,
            ),
        )
    }.body()

    suspend fun addToMyList(title: TitleSummary) {
        http.put("/my-list") {
            contentType(ContentType.Application.Json)
            setBody(title)
        }
    }

    suspend fun removeFromMyList(title: TitleSummary) {
        http.delete("/my-list/${title.type.name}/${title.tmdbId}")
    }

    suspend fun setWatched(change: WatchedChange) {
        http.post("/watched") {
            contentType(ContentType.Application.Json)
            setBody(change)
        }
    }

    suspend fun setSeriesWatched(change: SeriesWatchedChange) {
        http.post("/watched/series") {
            contentType(ContentType.Application.Json)
            setBody(change)
        }
    }

    suspend fun hideFromContinueWatching(title: TitleSummary) {
        http.delete("/continue-watching/${title.type.name}/${title.tmdbId}")
    }

    suspend fun reportProgress(report: ProgressReport) {
        http.post("/progress") {
            contentType(ContentType.Application.Json)
            setBody(report)
        }
    }

    private val images = ConcurrentHashMap<String, ImageBitmap>()

    /** Downloads and decodes a poster or backdrop, cached for the life of the app. Null when it cannot be loaded. */
    suspend fun image(url: String): ImageBitmap? {
        images[url]?.let { return it }
        return try {
            Image.makeFromEncoded(http.get(url).readRawBytes()).toComposeImageBitmap()
                .also { images[url] = it }
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
            null
        }
    }
}
