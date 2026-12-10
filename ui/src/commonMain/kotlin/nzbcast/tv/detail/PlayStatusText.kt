package nzbcast.tv.detail

import nzbcast.shared.PlayFailure
import nzbcast.shared.PlayTarget

/** What a failed episode card says in place of its runtime, in one short line. */
internal fun PlayFailure.cardText(): String = when (this) {
    PlayFailure.NoReleases -> "No releases yet"
    is PlayFailure.NothingPlays -> if (left > 0) "Didn't play · $left more to try" else "Unavailable"
    is PlayFailure.Unreachable -> "Couldn't connect · try again"
}

/** What a movie's or Continue's button says after a failure: what pressing it does next. */
internal fun PlayFailure.buttonText(): String = when (this) {
    PlayFailure.NoReleases -> "No releases yet"
    is PlayFailure.NothingPlays -> if (left > 0) "Try more releases" else "Choose a release"
    is PlayFailure.Unreachable -> "Try again"
}

/** Every release is dead, so pressing again opens the release chooser instead of trying to play. */
internal fun PlayFailure.opensChooser(): Boolean = this is PlayFailure.NothingPlays && left == 0

/** Nothing left to try for now: the card dims. */
internal fun PlayFailure.isUnavailable(): Boolean = this == PlayFailure.NoReleases || opensChooser()

/** The line at the top of the release chooser, when it opens because nothing played. */
internal fun PlayFailure.chooserNote(): String? = when {
    this !is PlayFailure.NothingPlays -> null
    dead == 1 -> "The only release is gone from Usenet or can't stream."
    else -> "All $dead releases are gone from Usenet or can't stream."
}

/** The failure for [target], if the last attempt to play it failed. */
internal fun PlayStatus.failureFor(target: PlayTarget): PlayFailure? =
    (this as? PlayStatus.Failed)?.takeIf { it.target == target }?.why

/** True when the status belongs to an episode of the season on screen, whose card shows it. */
internal fun DetailUiState.Loaded.statusIsOnCard(): Boolean {
    val episode = playStatus.target as? PlayTarget.Episode ?: return false
    return episode.season == selectedSeason
}
