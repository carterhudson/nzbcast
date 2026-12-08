package slothstream.tv.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import slothstream.tv.ui.SlothColors
import slothstream.tv.ui.TvButton
import kotlin.time.Duration.Companion.seconds

private const val COUNTDOWN_SECONDS = 10

/**
 * "Up next" with a countdown that plays [upNext] when it runs out. The countdown lives here, not in the view model,
 * so leaving the page stops it; leaving also dismisses the offer.
 */
@Composable
internal fun UpNextBanner(
    upNext: UpNext,
    onPlayClicked: () -> Unit,
    onCancelClicked: () -> Unit,
) {
    val currentOnPlay by rememberUpdatedState(onPlayClicked)
    val currentOnCancel by rememberUpdatedState(onCancelClicked)
    var secondsLeft by remember(upNext) { mutableIntStateOf(COUNTDOWN_SECONDS) }
    val playButton = remember { FocusRequester() }

    LaunchedEffect(upNext) {
        playButton.requestFocus()
        while (secondsLeft > 0) {
            delay(1.seconds)
            secondsLeft--
        }
        currentOnPlay()
    }
    DisposableEffect(upNext) { onDispose { currentOnCancel() } }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Up next · ${upNext.label}",
            style = MaterialTheme.typography.titleMedium,
            color = SlothColors.Lichen,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TvButton(
                modifier = Modifier.focusRequester(playButton),
                text = "Play in $secondsLeft",
                onClick = onPlayClicked,
            )
            TvButton(
                text = "Cancel",
                quiet = true,
                onClick = onCancelClicked,
            )
        }
    }
}
