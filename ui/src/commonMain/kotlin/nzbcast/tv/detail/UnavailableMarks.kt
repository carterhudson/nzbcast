package nzbcast.tv.detail

import nzbcast.shared.PlayTarget

/** True when [target] was marked unavailable: no release found, or every one dead, when last tried. */
internal fun DetailUiState.Loaded.isUnavailable(target: PlayTarget): Boolean = when (target) {
    is PlayTarget.Movie -> detail.unavailable
    is PlayTarget.Episode -> (episodes as? EpisodesState.Loaded)?.episodes.orEmpty().any {
        it.season == target.season && it.number == target.episode && it.unavailable
    }
}

/** The page with [target] marked as the server has just recorded it, so the mark shows without a reload. */
internal fun DetailUiState.Loaded.withUnavailable(
    target: PlayTarget,
    unavailable: Boolean,
): DetailUiState.Loaded = when (target) {
    is PlayTarget.Movie -> copy(detail = detail.copy(unavailable = unavailable))
    is PlayTarget.Episode -> when (val loaded = episodes) {
        is EpisodesState.Loaded -> copy(
            episodes = EpisodesState.Loaded(
                loaded.episodes.map { episode ->
                    val matches = episode.season == target.season && episode.number == target.episode
                    if (matches) episode.copy(unavailable = unavailable) else episode
                },
            ),
        )
        else -> this
    }
}
