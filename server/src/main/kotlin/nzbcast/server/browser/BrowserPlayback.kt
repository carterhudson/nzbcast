package nzbcast.server.browser

import io.github.carterhudson.usenet.ktor.StreamRegistry
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.time.Duration.Companion.seconds

/** Longer than ffprobe takes to read a release's header over Usenet, short enough to give up on a dead one. */
private val PROBE_TIMEOUT = 60.seconds

/**
 * Plays registered streams in a browser: probes each release once, picks how to deliver it, and runs ffmpeg for the
 * releases a browser cannot play as they are.
 */
class BrowserPlayback(
    private val streams: StreamRegistry,
    private val streamBaseUrl: String,
    private val audioLanguages: List<String>,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)

    /** One probe per stream, shared by every request for it: a seek must not wait for ffprobe again. */
    private val probes = ConcurrentHashMap<String, Deferred<ProbedMedia?>>()

    /** The loopback URL of a registered stream; null for an id the server never handed out. */
    fun streamUrl(id: String): String? = streams.get(id)?.let { "$streamBaseUrl/stream/$id" }

    suspend fun media(id: String): ProbedMedia? {
        val url = streamUrl(id) ?: return null
        val probing = probes.computeIfAbsent(id) { scope.async { probe(url) } }
        val media = probing.await()
        if (media == null) {
            val _ = probes.remove(id, probing) // let a later request try again
        }
        return media
    }

    suspend fun plan(
        id: String,
        codecs: BrowserCodecs,
    ): PlayPlan? = media(id)?.let { planFor(media = it, codecs = codecs, audioLanguages = audioLanguages) }

    /** Runs ffmpeg for [plan] into [out] until it finishes or the browser stops reading, then logs how it went. */
    suspend fun stream(
        id: String,
        plan: PlayPlan.Convert,
        startSeconds: Double,
        out: OutputStream,
    ): Unit = withContext(ioDispatcher) {
        val url = checkNotNull(streamUrl(id)) { "Stream $id is not registered" }
        val started = System.nanoTime()
        val process = ProcessBuilder(ffmpegArgs(plan = plan, input = url, startSeconds = startSeconds)).start()
        var speed = "unknown"
        val errors = StringBuilder()
        // Drained on its own thread so a full stderr pipe never stalls ffmpeg.
        val progress = thread(isDaemon = true, name = "ffmpeg-progress-$id") {
            process.errorStream.bufferedReader().forEachLine { line ->
                when {
                    line.startsWith("speed=") -> speed = line.removePrefix("speed=")
                    '=' !in line -> errors.appendLine(line)
                }
            }
        }
        var firstByteMillis: Long? = null
        try {
            runInterruptible(ioDispatcher) {
                val buffer = ByteArray(64 * 1024)
                val input = process.inputStream
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    if (firstByteMillis == null) firstByteMillis = (System.nanoTime() - started) / 1_000_000
                    out.write(buffer, 0, read)
                }
                out.flush()
            }
        } finally {
            process.destroyForcibly()
            process.waitFor(5, TimeUnit.SECONDS)
            progress.join(1_000)
            println(
                "Browser play $id: ${plan.describe()} from ${startSeconds}s, first byte after " +
                    "${firstByteMillis ?: "-"} ms, ffmpeg speed $speed" +
                    errors.toString().trim().takeIf { it.isNotEmpty() }?.let { ", errors: $it" }.orEmpty(),
            )
        }
    }

    private suspend fun probe(url: String): ProbedMedia? = withContext(ioDispatcher) {
        val process = ProcessBuilder("ffprobe", "-v", "error", "-show_format", "-show_streams", "-of", "json", url)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
        // Killing ffprobe is what ends the blocking read below; interrupting the thread would not.
        val deadline = launch {
            delay(PROBE_TIMEOUT)
            process.destroyForcibly()
        }
        try {
            ProbedMedia.parse(runInterruptible(ioDispatcher) { process.inputStream.bufferedReader().readText() })
        } finally {
            deadline.cancel()
            process.destroyForcibly()
        }
    }
}

private fun PlayPlan.Convert.describe(): String = listOf(
    "video ${video.codec} ${if (copyVideo) "copied" else "transcoded"}",
    audio?.let { "audio ${it.codec} ${if (copyAudio) "copied" else "to aac"}" } ?: "no audio",
).joinToString(", ")
