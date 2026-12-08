package slothstream.tv.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import slothstream.tv.ui.QrCode
import slothstream.tv.ui.SlothColors

/** A QR code for the remote page, so a phone can type or dictate the search instead. */
@Composable
internal fun PhoneRemoteHint(remoteUrl: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        QrCode(
            modifier = Modifier.size(120.dp),
            text = remoteUrl,
        )
        Text(
            text = "Search from your phone",
            style = MaterialTheme.typography.titleMedium,
            color = SlothColors.Lichen,
        )
    }
}
