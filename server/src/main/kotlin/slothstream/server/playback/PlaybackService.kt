package slothstream.server.playback

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import slothstream.server.Outcome
import slothstream.server.sources.SourceService
import slothstream.shared.PlayRequest
import slothstream.shared.PlayResult
import slothstream.shared.Source
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

private const val CATEGORY = "slothstream" // keeps these jobs out of any *arr's download categories
private const val MAX_ATTEMPTS = 20

/** Dead releases usually fail in seconds, so keep trying until this much time has gone, not a fixed few. */
private val SEARCH_BUDGET = 3.minutes
private val JOB_TIMEOUT = 90.seconds
private val POLL_INTERVAL = 1.seconds

class PlaybackService(
    private val sources: SourceService,
    private val nzbDav: NzbDavClient,
) {
    /**
     * Tries the chosen source, or the ranked list from the top, until one yields a playable file.
     * Dead releases fail fast in NzbDAV (missing articles), are remembered, and the next one is tried, until
     * [SEARCH_BUDGET] runs out or [MAX_ATTEMPTS] releases have failed.
     */
    suspend fun play(request: PlayRequest): PlayResult {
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
        for (source in candidates) {
            if (tried.isNotEmpty() && started.elapsedNow() > SEARCH_BUDGET) break
            tried += source.releaseName
            when (val attempt = attempt(source)) {
                is Outcome.Ok -> return PlayResult.Started(
                    streamUrl = attempt.value,
                    source = source,
                )
                is Outcome.Unavailable -> {
                    sources.markFailed(source.id)
                    lastReason = attempt.reason
                }
            }
        }
        return PlayResult.Failed(
            reason = lastReason,
            tried = tried,
        )
    }

    private suspend fun attempt(source: Source): Outcome<String> = try {
        val item = sources.item(source.id) ?: error("Unknown source")
        val jobId = nzbDav.addUrl(
            nzbUrl = item.link,
            category = CATEGORY,
        )
        val finished = withTimeoutOrNull(JOB_TIMEOUT) { awaitFinished(jobId) }
            ?: error("Timed out waiting for NzbDAV")
        when (finished.state) {
            JobState.FAILED -> error(finished.failMessage ?: "NzbDAV could not process the release")
            else -> {
                val file = nzbDav.videoFile(
                    category = CATEGORY,
                    jobName = finished.name,
                ) ?: error("No video file in the release")
                Outcome.Ok(nzbDav.streamUrl(file))
            }
        }
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        Outcome.Unavailable(
            service = "NzbDAV",
            reason = exception.message ?: exception::class.simpleName.orEmpty(),
        )
    }

    private suspend fun awaitFinished(jobId: String): JobStatus {
        while (true) {
            val status = nzbDav.status(jobId)
            if (status != null && status.state != JobState.RUNNING) return status
            delay(POLL_INTERVAL)
        }
    }
}
