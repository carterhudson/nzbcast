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

internal fun String.isVideoName() = VIDEO_EXTENSIONS.any { endsWith(it, ignoreCase = true) }

/**
 * Streams videos straight from Usenet articles, for releases posted as a plain video file or as RAR volumes that
 * store the video uncompressed. Any other packing cannot stream, so such a release counts as dead.
 */
class UsenetStreamer(private val pool: NntpPool) {
    // ponytail: open streams live as long as the server; each is a few KB of article ids. Expire them if it matters.
    private val streams = ConcurrentHashMap<String, UsenetFile>()

    suspend fun open(nzb: Nzb): UsenetOpenResult = try {
        if (anyArticleMissing(nzb)) {
            UsenetOpenResult.Dead("Articles missing from the provider")
        } else {
            plainVideo(nzb)?.let(::register) ?: storedRarVideo(nzb)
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
        val chunks = chunks(
            file = file,
            start = start,
            end = end,
        ).iterator()
        val window = ArrayDeque<Pair<Chunk, Deferred<YencPart>>>()

        fun fillWindow() {
            while (window.size < READ_AHEAD && chunks.hasNext()) {
                val chunk = chunks.next()
                window += chunk to async {
                    part(
                        file = chunk.file,
                        index = chunk.index,
                    )
                }
            }
        }

        fillWindow()
        while (window.isNotEmpty()) {
            val (chunk, download) = window.removeFirst()
            val part = download.await()
            fillWindow()

            channel.writeFully(
                part.data,
                chunk.from,
                chunk.until,
            )
            channel.flush()
        }
    }

    private suspend fun plainVideo(nzb: Nzb): UsenetFile? {
        val video = nzb.files
            .filter { it.name.isVideoName() }
            .maxByOrNull { file -> file.segments.sumOf { it.encodedBytes } }
            ?: return null

        val posted = posted(video)
        return UsenetFile(
            name = video.name,
            size = posted.size,
            pieces = listOf(
                VideoPiece(
                    file = posted,
                    offset = 0,
                    length = posted.size,
                ),
            ),
        )
    }

    /** Ready only if every volume holds an uncompressed, unencrypted slice of one video and the slices add up. */
    private suspend fun storedRarVideo(nzb: Nzb): UsenetOpenResult = coroutineScope {
        fun unsupported(reason: String) = UsenetOpenResult.Dead(reason)

        val volumes = Rar.volumes(nzb.files)
        if (volumes.isEmpty()) return@coroutineScope unsupported("No video or RAR volumes among the file names")

        val heads = volumes
            .map { volume -> async { download(volume.segments.first()) } }
            .awaitAll()

        val pieces = volumes.zip(heads).map { (volume, head) ->
            val entry = Rar.videoEntry(head.data)
                ?: return@coroutineScope unsupported("No video header in the first article of ${volume.name}")
            if (entry.encrypted) return@coroutineScope unsupported("Encrypted RAR")
            if (!entry.stored) return@coroutineScope unsupported("Compressed RAR")
            if (entry.dataOffset + entry.dataLength > head.fileSize) {
                return@coroutineScope unsupported("RAR data runs past the end of ${volume.name}")
            }

            entry to VideoPiece(
                file = PostedFile(
                    segments = volume.segments,
                    size = head.fileSize,
                    partSize = head.data.size,
                ),
                offset = entry.dataOffset,
                length = entry.dataLength,
            )
        }

        val (firstEntry, _) = pieces.first()
        val size = pieces.sumOf { (_, piece) -> piece.length }
        if (size != firstEntry.unpackedSize) {
            return@coroutineScope unsupported("RAR volumes hold $size bytes of ${firstEntry.unpackedSize}")
        }

        register(
            UsenetFile(
                name = firstEntry.name,
                size = size,
                pieces = pieces.map { (_, piece) -> piece },
            ),
        )
    }

    private suspend fun posted(file: NzbFile): PostedFile {
        val first = download(file.segments.first())
        return PostedFile(
            segments = file.segments,
            size = first.fileSize,
            partSize = first.data.size,
        )
    }

    private fun register(file: UsenetFile): UsenetOpenResult {
        val streamId = UUID
            .randomUUID()
            .toString()

        streams[streamId] = file
        return UsenetOpenResult.Ready(streamId)
    }

    private suspend fun part(
        file: PostedFile,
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

/** Bytes [from] until [until] of article [index] of [file]. */
private class Chunk(
    val file: PostedFile,
    val index: Int,
    val from: Int,
    val until: Int,
)

/** The article slices that hold video bytes [start] to [end] (inclusive), in order. */
private fun chunks(
    file: UsenetFile,
    start: Long,
    end: Long,
): Sequence<Chunk> = sequence {
    var pieceStart = 0L

    for (piece in file.pieces) {
        val pieceEnd = pieceStart + piece.length
        val overlapStart = maxOf(start, pieceStart)
        val overlapEnd = minOf(end + 1, pieceEnd)

        // From video coordinates to the posted file's.
        var position = piece.offset + (overlapStart - pieceStart)
        val stop = piece.offset + (overlapEnd - pieceStart)
        val partSize = piece.file.partSize.toLong()

        while (position < stop) {
            val index = (position / partSize).toInt()
            val partStart = index * partSize
            val until = minOf(stop, partStart + partSize)

            yield(
                Chunk(
                    file = piece.file,
                    index = index,
                    from = (position - partStart).toInt(),
                    until = (until - partStart).toInt(),
                ),
            )
            position = until
        }

        pieceStart = pieceEnd
    }
}

private class ArticleMissingException(messageId: String) : IOException("Article <$messageId> missing from the provider")
