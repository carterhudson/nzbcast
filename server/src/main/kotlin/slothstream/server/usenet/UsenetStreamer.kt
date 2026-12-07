package slothstream.server.usenet

import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.writeFully
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

private val VIDEO_EXTENSIONS = listOf(".mkv", ".mp4", ".m4v", ".avi", ".ts", ".mov", ".webm")

/** Articles checked with STAT before a release is played, spread across the whole release. */
private const val HEALTH_SAMPLE = 20

/** Articles downloaded ahead of the one being sent, so playback does not wait on each round trip. */
private const val READ_AHEAD = 8

/** Streams videos straight from Usenet articles, replacing NzbDAV for releases posted as plain video files. */
class UsenetStreamer(private val pool: NntpPool) {
    // ponytail: open streams live as long as the server; each is a few KB of article ids. Expire them if it matters.
    private val streams = ConcurrentHashMap<String, UsenetFile>()

    suspend fun open(nzb: Nzb): UsenetOpenResult = try {
        if (anyArticleMissing(nzb)) {
            UsenetOpenResult.Dead("Articles missing from the provider")
        } else {
            val video = nzb.files
                .filter { file -> VIDEO_EXTENSIONS.any { file.name.endsWith(it, ignoreCase = true) } }
                .maxByOrNull { file -> file.segments.sumOf { it.encodedBytes } }

            if (video == null) UsenetOpenResult.Unsupported else ready(video)
        }
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: ArticleMissingException) {
        UsenetOpenResult.Dead(exception.message.orEmpty())
    } catch (exception: Exception) {
        UsenetOpenResult.Unavailable(exception.message ?: exception::class.simpleName.orEmpty())
    }

    fun file(streamId: String): UsenetFile? = streams[streamId]

    /** Writes bytes [start] to [end] (inclusive) of [file] to [channel], downloading articles ahead. */
    suspend fun write(
        file: UsenetFile,
        start: Long,
        end: Long,
        channel: ByteWriteChannel,
    ) = coroutineScope {
        val lastIndex = (end / file.partSize).toInt()
        var nextIndex = (start / file.partSize).toInt()
        val window = ArrayDeque<Deferred<YencPart>>()

        fun fillWindow() {
            while (window.size < READ_AHEAD && nextIndex <= lastIndex) {
                val index = nextIndex++
                window += async {
                    part(
                        file = file,
                        index = index,
                    )
                }
            }
        }

        fillWindow()
        while (window.isNotEmpty()) {
            val part = window
                .removeFirst()
                .await()
            fillWindow()

            val from = maxOf(start, part.offset) - part.offset
            val until = minOf(end + 1, part.offset + part.data.size) - part.offset
            channel.writeFully(
                part.data,
                from.toInt(),
                until.toInt(),
            )
            channel.flush()
        }
    }

    private suspend fun ready(video: NzbFile): UsenetOpenResult {
        val first = download(video.segments.first())
        val streamId = UUID
            .randomUUID()
            .toString()

        streams[streamId] = UsenetFile(
            name = video.name,
            segments = video.segments,
            size = first.fileSize,
            partSize = first.data.size,
        )
        return UsenetOpenResult.Ready(streamId)
    }

    private suspend fun part(
        file: UsenetFile,
        index: Int,
    ): YencPart {
        val part = download(file.segments[index])
        val expectedOffset = index.toLong() * file.partSize
        if (part.offset != expectedOffset) throw IOException("Article $index starts at ${part.offset}, not $expectedOffset")
        return part
    }

    private suspend fun download(segment: NzbSegment): YencPart {
        val body = pool.use { connection -> connection.body(segment.messageId) }
            ?: throw ArticleMissingException(segment.messageId)
        return Yenc.decode(body)
    }

    private suspend fun anyArticleMissing(nzb: Nzb): Boolean = coroutineScope {
        val segments = nzb.files.flatMap { it.segments }
        if (segments.isEmpty()) return@coroutineScope true

        val count = minOf(
            segments.size,
            HEALTH_SAMPLE,
        )
        val sample = List(count) { segments[it * (segments.size - 1) / maxOf(1, count - 1)] }.distinct()

        sample
            .map { segment -> async { pool.use { connection -> connection.has(segment.messageId) } } }
            .awaitAll()
            .any { present -> !present }
    }
}

private class ArticleMissingException(messageId: String) : IOException("Article <$messageId> missing from the provider")
