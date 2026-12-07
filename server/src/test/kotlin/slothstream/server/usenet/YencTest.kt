package slothstream.server.usenet

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.zip.CRC32
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class YencTest {
    // Every byte value, so the escaped ones (NUL, LF, CR, '=') are covered.
    private val original = ByteArray(600) { it.toByte() }

    @Test
    fun aPartDecodesToItsBytesAndOffset() {
        val part = Yenc.decode(
            encode(
                data = original,
                begin = 1_001,
                fileSize = 5_000,
            ),
        )

        assertContentEquals(
            expected = original,
            actual = part.data,
        )
        assertEquals(
            expected = 1_000,
            actual = part.offset,
        )
        assertEquals(
            expected = 5_000,
            actual = part.fileSize,
        )
    }

    @Test
    fun aCorruptPartIsRejected() {
        val body = encode(
            data = original,
            begin = 1,
            fileSize = 600,
        )
        val middle = body.size / 2 // inside the data, past the header lines
        body[middle] = (body[middle] + 1).toByte()

        assertFailsWith<IOException> { Yenc.decode(body) }
    }

    private fun encode(
        data: ByteArray,
        begin: Long,
        fileSize: Long,
    ): ByteArray {
        val crc = CRC32()
            .apply { update(data) }
            .value
        val out = ByteArrayOutputStream()
        out.write("=ybegin part=1 line=128 size=$fileSize name=a file.mkv\n".toByteArray())
        out.write("=ypart begin=$begin end=${begin + data.size - 1}\n".toByteArray())

        data.forEachIndexed { index, byte ->
            val value = ((byte.toInt() and 0xFF) + 42) and 0xFF
            if (value == 0 || value == 10 || value == 13 || value == '='.code) {
                out.write('='.code)
                out.write((value + 64) and 0xFF)
            } else {
                out.write(value)
            }
            if (index % 128 == 127) out.write('\n'.code)
        }

        out.write("\n=yend size=${data.size} part=1 pcrc32=${crc.toString(16)}\n".toByteArray())
        return out.toByteArray()
    }
}
