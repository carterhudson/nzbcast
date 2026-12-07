package slothstream.server.sources

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import org.w3c.dom.Element
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import javax.xml.parsers.DocumentBuilderFactory

/** One search result. link is the NZB download URL, which carries the indexer key. */
data class NewznabItem(
    val guid: String,
    val title: String,
    val link: String,
    val sizeBytes: Long,
    val published: ZonedDateTime?,
)

/** Searches one Newznab indexer. Results come back as RSS XML, parsed with the JDK. */
class NewznabClient(
    private val http: HttpClient,
    private val baseUrl: String,
    private val apiKey: String,
) {
    suspend fun movie(imdbId: String): List<NewznabItem> = search(
        "t" to "movie",
        "imdbid" to imdbId.removePrefix("tt"),
    )

    suspend fun episode(
        tvdbId: Int,
        season: Int,
        episode: Int,
    ): List<NewznabItem> = search(
        "t" to "tvsearch",
        "tvdbid" to tvdbId.toString(),
        "season" to season.toString(),
        "ep" to episode.toString(),
    )

    private suspend fun search(vararg params: Pair<String, String>): List<NewznabItem> {
        val xml = http.get(baseUrl) {
            params.forEach { (name, value) -> parameter(name, value) }
            parameter("limit", "100")
            parameter("apikey", apiKey)
        }.bodyAsText()
        return parseNewznab(xml)
    }
}

internal fun parseNewznab(xml: String): List<NewznabItem> {
    val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.byteInputStream())
    val root = document.documentElement
    if (root.tagName == "error") error("Indexer error: ${root.getAttribute("description")}")
    val items = document.getElementsByTagName("item")
    return (0 until items.length).mapNotNull { index ->
        val item = items.item(index) as Element
        NewznabItem(
            guid = item.text("guid") ?: return@mapNotNull null,
            title = item.text("title") ?: return@mapNotNull null,
            link = item.text("link") ?: return@mapNotNull null,
            sizeBytes = (item.getElementsByTagName("enclosure").item(0) as? Element)
                ?.getAttribute("length")?.toLongOrNull() ?: 0,
            published = item.text("pubDate")?.let {
                runCatching { ZonedDateTime.parse(it, DateTimeFormatter.RFC_1123_DATE_TIME) }.getOrNull()
            },
        )
    }
}

private fun Element.text(tag: String): String? = getElementsByTagName(tag).item(0)?.textContent?.trim()
