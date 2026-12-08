package slothstream.tv.detail

import slothstream.shared.PlayTarget

/** Why playing failed; null while idle or still finding a source, which shows as a spinner. */
internal fun failureText(status: PlayStatus): String? = (status as? PlayStatus.Failed)?.message

/** True when the status belongs to an episode of the season on screen, whose card shows it. */
internal fun DetailUiState.Loaded.statusIsOnCard(): Boolean {
    val episode = playStatus.target as? PlayTarget.Episode ?: return false
    return episode.season == selectedSeason
}
