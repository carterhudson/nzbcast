package nzbcast.tv.detail

import nzbcast.tv.ui.episodeCode
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import nzbcast.shared.PlayTarget
import nzbcast.shared.ResumePoint
import nzbcast.tv.ui.AppColors
import nzbcast.tv.ui.TvButton

/**
 * Resume (when there is progress) or Play (movies), Start over, the My List toggle, and Sources. Shows without
 * progress have no Play button: they play from their episode cards. The first button takes [primaryAction].
 */
@Composable
internal fun ActionButtons(
    state: DetailUiState.Loaded,
    primaryAction: FocusRequester,
    onPlayClicked: () -> Unit,
    onContinueClicked: () -> Unit,
    onStartOverClicked: () -> Unit,
    onMyListClicked: () -> Unit,
    onSourcesClicked: () -> Unit,
) {
    val resume = state.detail.resume
    val isMovie = state.selectedSeason == null
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        if (resume != null) {
            TvButton(
                modifier = Modifier.focusRequester(primaryAction),
                text = state.playStatus.failureFor(resume.target)?.buttonText() ?: continueLabel(resume),
                primary = true,
                onClick = onContinueClicked,
            )
            if (resume.positionSeconds > 0) {
                TvButton(
                    text = "Start over",
                    onClick = onStartOverClicked,
                )
            }
        } else if (isMovie) {
            TvButton(
                modifier = Modifier.focusRequester(primaryAction),
                text = state.playStatus.failureFor(PlayTarget.Movie(state.detail.summary.tmdbId))?.buttonText()
                    ?: "Choose a release".takeIf { state.detail.unavailable }
                    ?: "Play",
                primary = true,
                onClick = onPlayClicked,
            )
        }
        TvButton(
            text = if (state.detail.inMyList) "✓ My List" else "+ My List",
            onClick = onMyListClicked,
        )
        if (resume != null || isMovie) {
            TvButton(
                text = "Sources",
                onClick = onSourcesClicked,
            )
        }
    }
    if (state.detail.watched) {
        Text(
            text = "✓ Watched",
            style = MaterialTheme.typography.bodyMedium,
            color = AppColors.Muted,
        )
    }
}

private fun continueLabel(resume: ResumePoint): String {
    val episode = (resume.target as? PlayTarget.Episode)?.let { episodeCode(season = it.season, episode = it.episode) }
    val from = resume.positionSeconds.takeIf { it > 0 }?.let { "from ${formatClock(it)}" }
    return listOfNotNull(if (from == null) "Play" else "Resume", episode, from).joinToString(" ")
}
