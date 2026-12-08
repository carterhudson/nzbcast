package slothstream.server.catalog

import slothstream.shared.PlayTarget
import slothstream.shared.ResumePoint
import slothstream.shared.WatchProgress
import kotlin.math.roundToInt

/** A resume point as a Continue watching card shows it. */
internal fun ResumePoint.toWatchProgress(): WatchProgress {
    val known = durationSeconds > 0 && positionSeconds > 0
    return WatchProgress(
        episode = (target as? PlayTarget.Episode)?.let { "S${it.season} E${it.episode}" },
        fraction = if (known) (positionSeconds / durationSeconds).toFloat().coerceIn(0f, 1f) else 0f,
        minutesLeft = if (known) ((durationSeconds - positionSeconds) / 60).roundToInt().coerceAtLeast(1) else null,
    )
}
