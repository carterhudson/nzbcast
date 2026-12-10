package nzbcast.tv.data

import androidx.compose.ui.graphics.ImageBitmap
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.plugins.HttpResponseValidator
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.timeout
import io.ktor.http.HttpStatusCode
import kotlinx.io.IOException
import nzbcast.shared.LogLine
import nzbcast.shared.RemoteQuery
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.put
import io.ktor.client.request.delete
import nzbcast.shared.ProgressReport
import nzbcast.shared.Source
import nzbcast.shared.SourcesRequest
import nzbcast.shared.WatchedChange
import nzbcast.shared.SeriesWatchedChange
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.client.statement.readRawBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.decodeToImageBitmap
import nzbcast.shared.EpisodeSummary
import nzbcast.shared.HomeFeed
import nzbcast.shared.MediaType
import nzbcast.shared.PlayRequest
import nzbcast.shared.PlayInfo
import nzbcast.shared.PlayResult
import nzbcast.shared.PlayTarget
import nzbcast.shared.TitleDetail
import nzbcast.shared.TitleSummary

/**
 * The app's view of the NzbCast server. [engine] is the platform's HTTP engine. [phoneBaseUrl] is the server's address
 * for a phone to open; it differs from [baseUrl] on the TV, which reaches its server at localhost.
 */
class ServerApi(
    private val baseUrl: String,
    engine: HttpClientEngineFactory<*>,
    private val phoneBaseUrl: String = baseUrl,
) {
    /** The settings form, for a phone on the LAN to open. */
    val settingsUrl: String
        get() = "$phoneBaseUrl/settings"

    /** The server's log as a text file, for a phone or browser to download. */
    val logsExportUrl: String
        get() = "$phoneBaseUrl/logs.txt"

    /** The remote page, where a phone types or dictates a search for the TV. */
    val remoteUrl: String
        get() = "$phoneBaseUrl/remote"

    /** False when the server is missing keys it needs, so Settings should open. */
    suspend fun isConfigured(): Boolean = http.get("/health").bodyAsText() == "ok"

    /** A stream's length and how a browser seeks in it, for a browser that decodes [videoCodecs] and [audioCodecs]. */
    suspend fun playInfo(
        streamId: String,
        videoCodecs: String,
        audioCodecs: String,
    ): PlayInfo = http.get("/play/$streamId/info") {
        parameter("video", videoCodecs)
        parameter("audio", audioCodecs)
    }.body()

    private val http = HttpClient(engine) {
        expectSuccess = true
        install(ContentNegotiation) { json() }
        install(HttpTimeout) { requestTimeoutMillis = 8 * 60 * 1000 } // /play walks fallbacks server-side
        defaultRequest { url(baseUrl) }
        HttpResponseValidator {
            // In the browser Ktor fails a request with a plain kotlin.Error ("Fail to fetch"), which callers'
            // `catch (Exception)` would miss; uncaught, it stops Compose. The JVM's own Errors are subclasses.
            handleResponseExceptionWithRequest { cause, _ ->
                if (cause::class == Error::class) throw IOException(cause.message, cause)
            }
        }
    }

    suspend fun home(): HomeFeed = http.get("/home").body()

    /** The server's log lines after [after]; every line it keeps when it has restarted since. */
    suspend fun logs(after: Long): List<LogLine> = http.get("/logs") { parameter("after", after) }.body()

    suspend fun clearLogs() {
        http.delete("/logs")
    }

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

    // Only touched from the main thread: callers are composables, and a suspended call resumes where it started.
    private val images = mutableMapOf<String, ImageBitmap>()

    /** Downloads and decodes a poster or backdrop, cached for the life of the app. Null when it cannot be loaded. */
    suspend fun image(url: String): ImageBitmap? {
        images[url]?.let { return it }
        return try {
            http.get(url).readRawBytes().decodeToImageBitmap()
                .also { images[url] = it }
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
            null
        }
    }
}
