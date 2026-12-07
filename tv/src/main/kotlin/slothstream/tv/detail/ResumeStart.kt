package slothstream.tv.detail

import slothstream.shared.ResumePoint
import slothstream.tv.player.StartPosition

/** Starts a little early, so a small offset between releases (a longer intro, a logo) lands before the spot. */
private const val REWIND_SECONDS = 10.0

/**
 * Where to start [resume] on the release that actually started ([playedSourceId]). The same release resumes at
 * the saved time; another one by the saved fraction, since its length can differ (PAL speed-up runs about 4% short).
 */
internal fun resumeStart(
    resume: ResumePoint,
    playedSourceId: String,
): StartPosition {
    val seconds = (resume.positionSeconds - REWIND_SECONDS).coerceAtLeast(0.0)
    if (seconds == 0.0 || resume.sourceId == playedSourceId || resume.durationSeconds <= 0) {
        return StartPosition.AtSeconds(seconds)
    }
    return StartPosition.AtFraction(seconds / resume.durationSeconds)
}
