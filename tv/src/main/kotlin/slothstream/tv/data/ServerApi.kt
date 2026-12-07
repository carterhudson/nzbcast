package slothstream.tv.data

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.statement.readRawBytes
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import org.jetbrains.skia.Image
import slothstream.shared.HomeFeed
import java.util.concurrent.ConcurrentHashMap

/** The TV app's view of the SlothStream server. Runs on the same box, so localhost by default. */
class ServerApi(
    baseUrl: String = System.getenv("SLOTHSTREAM_SERVER") ?: "http://localhost:8700",
) {
    private val http = HttpClient(CIO) {
        expectSuccess = true
        install(ContentNegotiation) { json() }
        defaultRequest { url(baseUrl) }
    }

    suspend fun home(): HomeFeed = http.get("/home").body()

    private val posters = ConcurrentHashMap<String, ImageBitmap>()

    /** Downloads and decodes a poster, cached for the life of the app. Null when it cannot be loaded. */
    suspend fun poster(url: String): ImageBitmap? {
        posters[url]?.let { return it }
        return try {
            Image.makeFromEncoded(http.get(url).readRawBytes()).toComposeImageBitmap()
                .also { posters[url] = it }
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
            null
        }
    }
}
