package nzbcast.server.logs

import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.io.PrintStream

/** Sends everything the server prints, standard output and errors alike, to [logs] as well as where it went before. */
fun captureOutput(logs: LogBuffer) {
    System.setOut(PrintStream(LineTee(System.out, logs), true, Charsets.UTF_8))
    System.setErr(PrintStream(LineTee(System.err, logs), true, Charsets.UTF_8))
}

/** Passes bytes on to [original], and each finished line to [logs]. */
private class LineTee(
    private val original: OutputStream,
    private val logs: LogBuffer,
) : OutputStream() {
    private val line = ByteArrayOutputStream()

    @Synchronized
    override fun write(byte: Int) {
        original.write(byte)
        if (byte == '\n'.code) {
            logs.add(line.toString(Charsets.UTF_8).trimEnd('\r'))
            line.reset()
        } else {
            line.write(byte)
        }
    }

    override fun flush() = original.flush()
}
