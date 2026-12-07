package slothstream.server.playback

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.basicAuth
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.request
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.encodeURLParameter
import io.ktor.http.encodeURLPath
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.w3c.dom.Element
import java.net.URI
import javax.xml.parsers.DocumentBuilderFactory

/**
 * NzbDAV through its SABnzbd-compatible API (adding jobs, job status) and its WebDAV
 * (finding the video inside a finished job, which streams from Usenet on read).
 */
class NzbDavClient(
    private val http: HttpClient,
    private val baseUrl: String,
    private val apiKey: String,
    private val webDavUser: String,
    private val webDavPassword: String,
) {
    /** Returns the job id. */
    suspend fun addUrl(
        nzbUrl: String,
        category: String,
    ): String {
        val response: AddResponse = api("addurl") {
            parameter("name", nzbUrl)
            parameter("cat", category)
        }
        return response.nzoIds.firstOrNull() ?: error("NzbDAV did not accept the NZB: ${response.error}")
    }

    /** Null while the job is still queued and not yet in history. */
    suspend fun status(jobId: String): JobStatus? {
        val response: HistoryResponse = api("history") { parameter("nzo_ids", jobId) }
        val slot = response.history.slots.firstOrNull { it.nzoId == jobId } ?: return null
        return JobStatus(
            state = when (slot.status) {
                "Completed" -> JobState.COMPLETED
                "Failed" -> JobState.FAILED
                else -> JobState.RUNNING
            },
            name = slot.name,
            failMessage = slot.failMessage,
        )
    }

    /** Removes a job from the queue or the history, files included. Best effort: a failure leaves the job behind. */
    suspend fun delete(jobId: String) {
        for (mode in listOf("queue", "history")) {
            try {
                api<String>(mode) {
                    parameter("name", "delete")
                    parameter("value", jobId)
                    parameter("del_files", 1)
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                // not in this list, or NzbDAV unreachable
            }
        }
    }

    /** The largest video in a finished job's folder. */
    suspend fun videoFile(
        category: String,
        jobName: String,
    ): DavFile? {
        val body = http.request("$baseUrl/content/$category/$jobName/".encodeURLPath()) {
            method = HttpMethod("PROPFIND")
            header("Depth", "1")
            basicAuth(webDavUser, webDavPassword)
        }.bodyAsText()
        return parsePropfind(body)
            .filter { file -> VIDEO_EXTENSIONS.any { file.path.endsWith(it, ignoreCase = true) } }
            .maxByOrNull { it.sizeBytes }
    }

    // ponytail: credentials ride in the URL handed to mpv on the same box; proxy ranges through the server
    // instead if the TV app ever runs elsewhere.
    fun streamUrl(file: DavFile): String {
        val base = URI(baseUrl)
        val credentials = "${webDavUser.encodeURLParameter()}:${webDavPassword.encodeURLParameter()}"
        return "${base.scheme}://$credentials@${base.authority}${file.path.encodeURLPath()}"
    }

    private suspend inline fun <reified T> api(
        mode: String,
        crossinline configure: io.ktor.client.request.HttpRequestBuilder.() -> Unit,
    ): T = http.get("$baseUrl/api") {
        parameter("mode", mode)
        parameter("output", "json")
        parameter("apikey", apiKey)
        configure()
    }.body()

    private companion object {
        val VIDEO_EXTENSIONS = listOf(".mkv", ".mp4", ".m4v", ".avi", ".ts", ".mov", ".webm")
    }
}

@Serializable
private data class AddResponse(
    @SerialName("nzo_ids") val nzoIds: List<String> = emptyList(),
    val error: String? = null,
)

@Serializable
private data class HistoryResponse(val history: History)

@Serializable
private data class History(val slots: List<HistorySlot> = emptyList())

@Serializable
private data class HistorySlot(
    @SerialName("nzo_id") val nzoId: String,
    val name: String,
    val status: String,
    @SerialName("fail_message") val failMessage: String? = null,
)

/** Reads hrefs and sizes from a WebDAV multistatus. Paths come back decoded and without the host. */
internal fun parsePropfind(xml: String): List<DavFile> {
    val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
    val document = factory.newDocumentBuilder().parse(xml.byteInputStream())
    val responses = document.getElementsByTagNameNS("DAV:", "response")
    return (0 until responses.length).mapNotNull { index ->
        val response = responses.item(index) as Element

        val href = response
            .getElementsByTagNameNS(
                "DAV:",
                "href"
            )
            .item(0)
            ?.textContent
            ?: return@mapNotNull null

        val size = response
            .getElementsByTagNameNS(
                "DAV:",
                "getcontentlength"
            )
            .item(0)
            ?.textContent
            ?.toLongOrNull()
            ?: return@mapNotNull null // folders have no length

        DavFile(
            // URI.path decodes %XX but keeps "+"; URLDecoder would turn "DD+5.1" into "DD 5.1".
            path = URI(href).path ?: href,
            sizeBytes = size,
        )
    }
}
