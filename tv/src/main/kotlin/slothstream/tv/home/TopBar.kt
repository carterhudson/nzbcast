package slothstream.tv.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import slothstream.tv.ui.TvButton

@Composable
internal fun TopBar(
    searchButton: FocusRequester,
    onSearchClicked: () -> Unit,
    onMoonlightClicked: () -> Unit,
    onSettingsClicked: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = "SlothStream",
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(modifier = Modifier.weight(1f))
        TvButton(
            modifier = Modifier.focusRequester(searchButton),
            text = "Search",
            quiet = true,
            onClick = onSearchClicked,
        )
        TvButton(
            text = "Moonlight",
            quiet = true,
            onClick = onMoonlightClicked,
        )
        TvButton(
            text = "Settings",
            quiet = true,
            onClick = onSettingsClicked,
        )
    }
}
