package slothstream.server.usenet

import io.ktor.utils.io.ByteChannel
import io.ktor.utils.io.readRemaining
import kotlinx.coroutines.test.runTest
import kotlinx.io.readByteArray
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs

class UsenetStreamerTest {
    // 250 bytes posted as three articles of 100, 100 and 50.
    private val video = ByteArray(250) { (it * 7).toByte() }
    private val articles = (0 until 3).associate { index ->
        val start = index * 100
        val end = minOf(start + 100, video.size)
        "part$index@test" to yencEncode(
            data = video.copyOfRange(start, end),
            begin = start + 1L,
            fileSize = video.size.toLong(),
        )
    }
    private val nzb = Nzb(
        listOf(
            NzbFile(
                name = "Show.S01E01.mkv",
                segments = articles.keys.mapIndexed { index, messageId ->
                    NzbSegment(
                        number = index + 1,
                        encodedBytes = 100,
                        messageId = messageId,
                    )
                },
            ),
        ),
    )

    @Test
    fun aRangeAcrossArticlesStreamsTheRightBytes() = runTest {
        val streamer = UsenetStreamer(
            NntpPool(
                size = 4,
                connect = { NntpConnection(Socket("127.0.0.1", fakeProvider())).open(user = null, password = null) },
            ),
        )

        val opened = streamer.open(nzb)
        assertIs<UsenetOpenResult.Ready>(opened)
        val file = streamer.file(opened.streamId)!!
        assertEquals(
            expected = 250,
            actual = file.size,
        )

        val channel = ByteChannel()
        streamer.write(
            file = file,
            start = 150,
            end = 230,
            channel = channel,
        )
        channel.flushAndClose()

        assertContentEquals(
            expected = video.copyOfRange(150, 231),
            actual = channel
                .readRemaining()
                .readByteArray(),
        )
    }

    @Test
    fun rangeHeadersParse() {
        assertEquals(
            expected = 0L..249L,
            actual = parseRange(header = "bytes=0-", size = 250),
        )
        assertEquals(
            expected = 200L..249L,
            actual = parseRange(header = "bytes=-50", size = 250),
        )
        assertEquals(
            expected = 10L..249L,
            actual = parseRange(header = "bytes=10-9999", size = 250),
        )
    }

    @Test
    fun aRangeAcrossRarVolumesStreamsTheRightBytes() = runTest {
        // The 250-byte video stored in two RAR 4 volumes of 130 and 120 bytes, each posted as 100-byte articles.
        val volumes = listOf(
            "Show.rar" to rar4Volume(name = "Show.S01E01.mkv", data = video.copyOfRange(0, 130), unpackedSize = 250),
            "Show.r00" to rar4Volume(name = "Show.S01E01.mkv", data = video.copyOfRange(130, 250), unpackedSize = 250),
        )
        val rarArticles = mutableMapOf<String, ByteArray>()
        val files = volumes.map { (name, bytes) ->
            val segments = (0 until bytes.size step 100).mapIndexed { index, start ->
                val messageId = "$name-$index@test"
                rarArticles[messageId] = yencEncode(
                    data = bytes.copyOfRange(start, minOf(start + 100, bytes.size)),
                    begin = start + 1L,
                    fileSize = bytes.size.toLong(),
                )
                NzbSegment(
                    number = index + 1,
                    encodedBytes = 100,
                    messageId = messageId,
                )
            }
            NzbFile(
                name = name,
                segments = segments,
            )
        }
        val streamer = UsenetStreamer(
            NntpPool(
                size = 4,
                connect = {
                    NntpConnection(Socket("127.0.0.1", fakeProvider(rarArticles))).open(user = null, password = null)
                },
            ),
        )

        val opened = streamer.open(Nzb(files))
        assertIs<UsenetOpenResult.Ready>(opened)
        val file = streamer.file(opened.streamId)!!
        assertEquals(
            expected = 250,
            actual = file.size,
        )

        val channel = ByteChannel()
        streamer.write(
            file = file,
            start = 100,
            end = 249,
            channel = channel,
        )
        channel.flushAndClose()

        assertContentEquals(
            expected = video.copyOfRange(100, 250),
            actual = channel
                .readRemaining()
                .readByteArray(),
        )
    }

    /** Serves [articles] on one connection; STAT and BODY only. Returns its port. */
    private fun fakeProvider(articles: Map<String, ByteArray> = this.articles): Int {
        val server = ServerSocket(0)
        thread(isDaemon = true) {
            server.accept().use { client ->
                val reader = client.getInputStream().bufferedReader(Charsets.ISO_8859_1)
                val writer = client.getOutputStream()
                writer.write("200 ready\r\n".toByteArray())
                while (true) {
                    val line = reader.readLine() ?: break
                    val messageId = line.substringAfter('<').substringBefore('>')
                    val article = articles[messageId]
                    when {
                        line == "QUIT" -> break
                        article == null -> writer.write("430 no such article\r\n".toByteArray())
                        line.startsWith("STAT") -> writer.write("223 exists\r\n".toByteArray())
                        line.startsWith("BODY") -> {
                            writer.write("222 body\r\n".toByteArray())
                            // Dot-stuff lines that start with a dot, as a real server does.
                            article
                                .toString(Charsets.ISO_8859_1)
                                .trimEnd('\n')
                                .split('\n')
                                .forEach { articleLine ->
                                    val stuffed = if (articleLine.startsWith(".")) ".$articleLine" else articleLine
                                    writer.write("$stuffed\r\n".toByteArray(Charsets.ISO_8859_1))
                                }
                            writer.write(".\r\n".toByteArray())
                        }
                    }
                }
            }
            server.close()
        }
        return server.localPort
    }
}
