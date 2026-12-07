package slothstream.tv.detail

import slothstream.shared.PlayTarget

/** The status line for [status] and whether it is a failure; null when idle. */
internal fun statusText(status: PlayStatus): Pair<String, Boolean>? = when (status) {
    PlayStatus.Idle -> null
    is PlayStatus.Finding -> "Finding a source…" to false
    is PlayStatus.Failed -> status.message to true
}

/** True when the status belongs to an episode of the season on screen, whose card shows it. */
internal fun DetailUiState.Loaded.statusIsOnCard(): Boolean {
    val episode = playStatus.target as? PlayTarget.Episode ?: return false
    return episode.season == selectedSeason
}
