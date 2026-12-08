package slothstream.server.playback

import slothstream.server.sources.LanguagePreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import slothstream.server.Outcome
import slothstream.server.sources.SourceService
import slothstream.server.usenet.Nzb
import slothstream.server.usenet.UsenetOpenResult
import slothstream.server.usenet.UsenetStreamer
import slothstream.shared.PlayRequest
import slothstream.shared.PlayResult
import slothstream.shared.Source
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

private const val CATEGORY = "slothstream" // keeps these jobs out of any *arr's download categories
private const val MAX_ATTEMPTS = 20

/** Releases tried at once; the first that is ready plays and the others are cancelled. */
private const val PARALLEL_ATTEMPTS = 3

/** Dead releases usually fail in seconds, so keep trying until this much time has gone, not a fixed few. */
private val SEARCH_BUDGET = 3.minutes

/** When a lower-ranked release is ready first, how long a better one still starting may take to catch up. */
private val BETTER_RELEASE_GRACE = 10.seconds
private val JOB_TIMEOUT = 90.seconds
private val POLL_INTERVAL = 1.seconds

class PlaybackService(
    private val sources: SourceService,
    private val nzbDav: NzbDavClient,
    private val languages: LanguagePreferences,
    private val usenet: UsenetStreamer?,
    private val streamBaseUrl: String,
) {
    /**
     * Tries the chosen source, or the ranked list from the top, until one yields a playable file.
     * Dead releases fail fast in NzbDAV (missing articles), are remembered, and the next one is tried, until
     * [SEARCH_BUDGET] runs out or [MAX_ATTEMPTS] releases have failed.
     */
    suspend fun play(request: PlayRequest): PlayResult {
        request.failedSourceId?.let { sources.markFailed(it) }
        val ranked = when (val outcome = sources.sources(request.target)) {
            is Outcome.Ok -> outcome.value
            is Outcome.Unavailable -> return PlayResult.Failed(
                reason = "${outcome.service}: ${outcome.reason}",
                tried = emptyList(),
            )
        }
        val candidates = when (val chosen = request.sourceId) {
            null -> {
                val preferred = ranked.firstOrNull { it.id == request.preferredSourceId && !it.previouslyFailed }
                (listOfNotNull(preferred) + ranked.filterNot { it.previouslyFailed || it == preferred }).take(MAX_ATTEMPTS)
            }
            else -> listOfNotNull(ranked.firstOrNull { it.id == chosen })
        }
        if (candidates.isEmpty()) {
            return PlayResult.Failed(
                reason = "No releases found",
                tried = emptyList(),
            )
        }
        val tried = mutableListOf<String>()
        var lastReason = ""
        val started = TimeSource.Monotonic.markNow()
        val playing = firstSuccess(
            candidates = candidates,
            parallelism = PARALLEL_ATTEMPTS,
            grace = BETTER_RELEASE_GRACE,
            keepStarting = { started.elapsedNow() < SEARCH_BUDGET },
            onStarted = { tried += it.releaseName },
            onUnavailable = { _, reason -> lastReason = reason },
            attempt = ::attempt,
        )
        return playing?.let { (source, streamUrl) ->
            PlayResult.Started(
                streamUrl = streamUrl,
                source = source,
                languageCodes = languages.audio.trackCodes,
                subtitleCodes = languages.subtitles.trackCodes,
                subtitlesAlways = languages.subtitlesAlways,
            )
        } ?: PlayResult.Failed(
            reason = lastReason,
            tried = tried,
        )
    }

    /**
     * Only a release NzbDAV reports broken (missing articles, bad archive, no video) is marked failed. A timeout or an
     * unreachable NzbDAV or indexer says nothing about the release, so it stays eligible.
     */
    private suspend fun attempt(source: Source): Outcome<String> {
        var jobId: String? = null

        return try {
            val item = sources.item(source.id) ?: error("Unknown source")

            if (usenet != null) {
                val opened = usenet.open(Nzb.parse(sources.nzb(item)))
                usenetOutcome(
                    source = source,
                    opened = opened,
                )?.let { return it }
            }

            val addedJobId = nzbDav.addUrl(
                nzbUrl = item.link,
                category = CATEGORY,
            )
            jobId = addedJobId

            val finished = withTimeoutOrNull(JOB_TIMEOUT) { awaitFinished(addedJobId) }
                ?: run {
                    nzbDav.delete(addedJobId)
                    error("Timed out waiting for NzbDAV")
                }

            playableStream(
                source = source,
                finished = finished,
            )
        } catch (exception: CancellationException) {
            // Another release won, so this job is no longer wanted; delete it even though this coroutine is cancelled.
            jobId?.let { withContext(NonCancellable) { nzbDav.delete(it) } }
            throw exception
        } catch (exception: Exception) {
            Outcome.Unavailable(
                service = "NzbDAV",
                reason = exception.message ?: exception::class.simpleName.orEmpty(),
            )
        }
    }

    /** Null when the release is not a plain video, so NzbDAV should handle it. */
    private suspend fun usenetOutcome(
        source: Source,
        opened: UsenetOpenResult,
    ): Outcome<String>? = when (opened) {
        is UsenetOpenResult.Ready -> Outcome.Ok("$streamBaseUrl/stream/${opened.streamId}")
        is UsenetOpenResult.Dead -> {
            sources.markFailed(source.id)
            Outcome.Unavailable(
                service = "Usenet",
                reason = opened.reason,
            )
        }
        is UsenetOpenResult.Unavailable -> Outcome.Unavailable(
            service = "Usenet",
            reason = opened.reason,
        )
        is UsenetOpenResult.Unsupported -> {
            // journald keeps this; count with: journalctl --user -u slothstream-server | grep "NzbDAV fallback"
            System.err.println("NzbDAV fallback: ${source.releaseName}: ${opened.reason}")
            null
        }
    }

    private suspend fun playableStream(
        source: Source,
        finished: JobStatus,
    ): Outcome<String> = when (finished.state) {
        JobState.FAILED -> {
            sources.markFailed(source.id)
            error(finished.failMessage ?: "NzbDAV could not process the release")
        }
        else -> {
            val file = nzbDav.videoFile(
                category = CATEGORY,
                jobName = finished.name,
            ) ?: run {
                sources.markFailed(source.id)
                error("No video file in the release")
            }
            Outcome.Ok(nzbDav.streamUrl(file))
        }
    }

    private suspend fun awaitFinished(jobId: String): JobStatus {
        while (true) {
            val status = nzbDav.status(jobId)
            if (status != null && status.state != JobState.RUNNING) return status
            delay(POLL_INTERVAL)
        }
    }
}

/**
 * Runs [attempt] on up to [parallelism] candidates at once, in list order (best first), and returns the best that
 * succeeds with its value, cancelling the others. A failure starts the next candidate while [keepStarting] holds.
 * Once one succeeds, better candidates still running get up to [grace] to succeed too; nothing new starts meanwhile.
 * The callbacks run one at a time on the caller's coroutine, so they may touch plain state.
 */
internal suspend fun <T, R> firstSuccess(
    candidates: List<T>,
    parallelism: Int,
    grace: Duration,
    keepStarting: () -> Boolean,
    onStarted: (T) -> Unit,
    onUnavailable: (T, String) -> Unit,
    attempt: suspend (T) -> Outcome<R>,
): Pair<T, R>? = coroutineScope {
    val finished = Channel<Pair<IndexedValue<T>, Outcome<R>>>(Channel.UNLIMITED)
    val waiting = ArrayDeque(candidates.withIndex().toList())
    val running = mutableSetOf<Int>()
    fun startNext() {
        val candidate = waiting.removeFirstOrNull() ?: return
        onStarted(candidate.value)
        running += candidate.index
        launch { finished.send(candidate to attempt(candidate.value)) }
    }
    repeat(parallelism) { startNext() }
    var best: Pair<IndexedValue<T>, R>? = null
    fun bestIndex() = best?.first?.index ?: Int.MAX_VALUE
    suspend fun takeResult() {
        val (candidate, outcome) = finished.receive()
        running -= candidate.index
        when (outcome) {
            is Outcome.Ok -> if (candidate.index < bestIndex()) best = candidate to outcome.value
            is Outcome.Unavailable -> {
                onUnavailable(candidate.value, outcome.reason)
                if (best == null && keepStarting()) startNext()
            }
        }
    }
    while (best == null && running.isNotEmpty()) takeResult()
    withTimeoutOrNull(grace) {
        while (running.any { it < bestIndex() }) takeResult()
    }
    coroutineContext.cancelChildren()
    best?.let { (candidate, value) -> candidate.value to value }
}
