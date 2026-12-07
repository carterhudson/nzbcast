package slothstream.tv.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import slothstream.shared.PlayTarget
import slothstream.shared.ResumePoint
import slothstream.tv.ui.SlothColors
import slothstream.tv.ui.TvButton

/**
 * Continue (when there is progress), Play (movies), and the My List toggle. Shows have no Play button: they play
 * from their episode cards. The first button takes [primaryAction].
 */
@Composable
internal fun ActionButtons(
    state: DetailUiState.Loaded,
    primaryAction: FocusRequester,
    onPlayClicked: () -> Unit,
    onContinueClicked: () -> Unit,
    onMyListClicked: () -> Unit,
) {
    val resume = state.detail.resume
    val isMovie = state.selectedSeason == null
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        if (resume != null) {
            TvButton(
                modifier = Modifier.focusRequester(primaryAction),
                text = continueLabel(resume),
                onClick = onContinueClicked,
            )
        }
        if (isMovie) {
            TvButton(
                modifier = if (resume == null) Modifier.focusRequester(primaryAction) else Modifier,
                text = if (resume == null) "Play" else "Start over",
                onClick = onPlayClicked,
            )
        }
        TvButton(
            text = if (state.detail.inMyList) "✓ My List" else "+ My List",
            onClick = onMyListClicked,
        )
    }
    if (state.detail.watched) {
        Text(
            text = "✓ Watched",
            style = MaterialTheme.typography.bodyMedium,
            color = SlothColors.Lichen,
        )
    }
}

private fun continueLabel(resume: ResumePoint): String {
    val episode = (resume.target as? PlayTarget.Episode)?.let { "S%02dE%02d".format(it.season, it.episode) }
    val from = resume.positionSeconds.takeIf { it > 0 }?.let { "from ${formatClock(it)}" }
    return listOfNotNull(if (from == null) "Play" else "Resume", episode, from).joinToString(" ")
}
