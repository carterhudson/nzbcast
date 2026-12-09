package slothstream.server.usenet

import io.github.carterhudson.usenet.UsenetFile
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** Opened videos by stream id, so mpv can ask for their bytes at /stream/{id}. */
class StreamRegistry {
    // ponytail: open streams live as long as the server; each is a few KB of article ids. Expire them if it matters.
    private val files = ConcurrentHashMap<String, UsenetFile>()

    fun register(file: UsenetFile): String = UUID.randomUUID().toString().also { files[it] = file }

    fun get(id: String): UsenetFile? = files[id]
}
