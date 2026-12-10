package nzbcast.tv.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import nzbcast.tv.ui.LocalQrCode
import nzbcast.tv.ui.AppColors

/** A QR code for the remote page, so a phone can type or dictate the search instead; nothing without a QR code. */
@Composable
internal fun PhoneRemoteHint(remoteUrl: String) {
    val qrCode = LocalQrCode.current ?: return
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        qrCode(Modifier.size(120.dp), remoteUrl)
        Text(
            text = "Search from your phone",
            style = MaterialTheme.typography.titleMedium,
            color = AppColors.Muted,
        )
    }
}
