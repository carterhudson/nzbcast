package nzbcast.web

import kotlinx.browser.document
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import nzbcast.shared.PlayInfo
import nzbcast.tv.detail.formatClock
import nzbcast.tv.input.PadButton
import nzbcast.tv.player.PlaybackEnd
import nzbcast.tv.player.PlaybackPosition
import org.w3c.dom.HTMLElement
import org.w3c.dom.HTMLInputElement
import org.w3c.dom.HTMLVideoElement
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** How often the position goes to the server, as the TV polls mpv. */
private val PROGRESS_INTERVAL = 5.seconds

/** Seeks wait this long for the next press, so holding Left or Right restarts the stream once, not every repeat. */
private val SEEK_SETTLE = 600.milliseconds

private const val SKIP_BACK_SECONDS = 10.0
private const val SKIP_FORWARD_SECONDS = 30.0

/**
 * A video element over the whole page, with a bar for pausing and seeking. A stream that ffmpeg converts has no length
 * the browser can seek in, so seeking asks the server again from the new time ([PlayInfo.seeksByRestart]).
 * ponytail: no stall detection and no Next episode, unlike the TV's mpv; add them when browsers are used for binges.
 */
internal class PlayerOverlay(
    private val streamId: String,
    /** The codecs this browser decodes, as the server's video and audio query parameters. */
    private val codecQuery: String,
    private val info: PlayInfo,
    title: String,
    startSeconds: Double,
    private val onProgress: (PlaybackPosition) -> Unit,
    private val onClosed: (PlaybackEnd) -> Unit,
) {
    private val scope = MainScope()
    private val root = document.createElement("div").unsafeCast<HTMLElement>()
    private val video: HTMLVideoElement
    private val toggle: HTMLElement
    private val seek: HTMLInputElement
    private val clock: HTMLElement

    /** Where the current stream starts in the release: a restarted stream counts its time from there. */
    private var offset = 0.0
    private var pendingSeek: Double? = null
    private var seekJob: Job? = null
    private var reportedAt = kotlin.time.TimeSource.Monotonic.markNow()
    private var closed = false

    private val position: Double
        get() = pendingSeek ?: (offset + video.currentTime)

    init {
        root.setAttribute(
            "style",
            "position:fixed;inset:0;z-index:1000;background:#000;color:#fff;font:16px system-ui,sans-serif",
        )
        root.innerHTML = """
            <video autoplay playsinline style="width:100%;height:100%;object-fit:contain"></video>
            <div style="position:absolute;left:0;right:0;top:0;padding:20px 28px;font-size:22px;
                background:linear-gradient(#000a,#0000)" data-title></div>
            <div style="position:absolute;left:0;right:0;bottom:0;display:flex;gap:16px;align-items:center;
                padding:20px 28px;background:linear-gradient(#0000,#000a)">
              <button type="button" data-toggle style="min-width:90px">Pause</button>
              <input type="range" min="0" step="1" data-seek style="flex:1" aria-label="Position">
              <span data-clock style="font-variant-numeric:tabular-nums">0:00 / 0:00</span>
              <button type="button" data-close>Close</button>
            </div>
        """.trimIndent()
        document.body?.appendChild(root)
        video = element("video")
        toggle = element("[data-toggle]")
        seek = element("[data-seek]")
        clock = element("[data-clock]")
        element<HTMLElement>("[data-title]").textContent = title
        seek.max = info.durationSeconds.toLong().toString()

        video.addEventListener("timeupdate", { onTime() })
        video.addEventListener("ended", { close() })
        video.addEventListener("click", { togglePause() })
        video.addEventListener("play", { toggle.textContent = "Pause" })
        video.addEventListener("pause", { toggle.textContent = "Play" })
        toggle.addEventListener("click", { togglePause() })
        seek.addEventListener("change", { playFrom(seek.value.toDouble()) })
        element<HTMLElement>("[data-close]").addEventListener("click", { close() })
        playFrom(startSeconds)
    }

    fun onPress(button: PadButton) {
        when (button) {
            PadButton.CONFIRM, PadButton.CONFIRM_HELD -> togglePause()
            PadButton.LEFT -> seekSoon(position - SKIP_BACK_SECONDS)
            PadButton.RIGHT -> seekSoon(position + SKIP_FORWARD_SECONDS)
            PadButton.BACK -> close()
            PadButton.UP, PadButton.DOWN, PadButton.NORTH, PadButton.NORTH_HELD, PadButton.WEST -> Unit
        }
    }

    /** Stops the stream, so the server stops converting it, and reports where it stopped. Safe to call twice. */
    fun close() {
        if (closed) return
        closed = true
        val end = PlaybackEnd(
            position = PlaybackPosition(
                positionSeconds = position,
                durationSeconds = info.durationSeconds,
            ),
            stalled = false,
            nextRequested = false,
        )
        scope.cancel()
        video.pause()
        video.removeAttribute("src")
        video.load()
        root.remove()
        onClosed(end)
    }

    private fun seekSoon(seconds: Double) {
        pendingSeek = seconds.coerceIn(0.0, info.durationSeconds)
        showTime()
        seekJob?.cancel()
        seekJob = scope.launch {
            delay(SEEK_SETTLE)
            pendingSeek?.let { playFrom(it) }
        }
    }

    private fun playFrom(seconds: Double) {
        pendingSeek = null
        val target = seconds.coerceIn(0.0, info.durationSeconds)
        if (info.seeksByRestart) {
            offset = target
            video.src = "/play/$streamId?start=${target.toLong()}&$codecQuery"
            return
        }
        if (video.src.isEmpty()) video.src = "/play/$streamId?$codecQuery"
        video.currentTime = target
    }

    private fun togglePause() {
        if (video.paused) video.play() else video.pause()
    }

    private fun onTime() {
        showTime()
        if (reportedAt.elapsedNow() < PROGRESS_INTERVAL) return
        reportedAt = kotlin.time.TimeSource.Monotonic.markNow()
        onProgress(
            PlaybackPosition(
                positionSeconds = position,
                durationSeconds = info.durationSeconds,
            ),
        )
    }

    private fun showTime() {
        if (document.activeElement != seek) seek.value = position.toLong().toString()
        clock.textContent = "${formatClock(position)} / ${formatClock(info.durationSeconds)}"
    }

    private fun <T : HTMLElement> element(selector: String): T =
        checkNotNull(root.querySelector(selector)) { "Player overlay has no $selector" }.unsafeCast()
}
