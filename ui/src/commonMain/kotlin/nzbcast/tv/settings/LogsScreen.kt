package nzbcast.tv.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import nzbcast.shared.LogLine
import nzbcast.tv.ui.AppColors
import nzbcast.tv.ui.AppTheme
import nzbcast.tv.ui.LocalQrCode
import nzbcast.tv.ui.TvButton

@Composable
fun LogsScreen(state: LogsUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        ExportLog(url = state.exportUrl)
        if (state.unreachable) {
            Text(
                text = "The server is not answering. These are the lines from before.",
                style = MaterialTheme.typography.bodyLarge,
                color = AppColors.Muted,
            )
        }
        LogLines(lines = state.lines)
    }
}

/** A QR code to download the log on a phone; a button where there is no QR code, as in a browser. */
@Composable
private fun ExportLog(url: String) {
    val qrCode = LocalQrCode.current
    if (qrCode == null) {
        val uriHandler = LocalUriHandler.current
        TvButton(
            text = "Download the log",
            onClick = { uriHandler.openUri(url) },
        )
        return
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        qrCode(Modifier.size(112.dp), url)
        Text(
            text = "Scan to download the log, to share it",
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

/** The lines, newest at the bottom. It follows new lines while the last one is in view; Up scrolls back. */
@Composable
private fun LogLines(lines: List<LogLine>) {
    val listState = rememberLazyListState()
    LaunchedEffect(lines.lastOrNull()?.seq) {
        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
        val following = lastVisible >= listState.layoutInfo.totalItemsCount - 2
        if (following && lines.isNotEmpty()) listState.scrollToItem(lines.lastIndex)
    }
    if (lines.isEmpty()) {
        Text(
            text = "Nothing logged yet",
            style = MaterialTheme.typography.bodyLarge,
            color = AppColors.Muted,
        )
        return
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .height(520.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(AppColors.Raised),
        state = listState,
        contentPadding = PaddingValues(vertical = 8.dp),
    ) {
        items(
            items = lines,
            key = { it.seq },
        ) { line -> LogRow(line) }
    }
}

/** One line, focusable so the D-pad scrolls through them. */
@Composable
private fun LogRow(line: LogLine) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .background(if (focused) AppColors.Background else AppColors.Raised)
            .padding(
                horizontal = 16.dp,
                vertical = 2.dp,
            ),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = line.time,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = AppColors.Muted,
        )
        Text(
            text = line.text,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = if (focused) AppColors.Accent else AppColors.Text,
        )
    }
}

@Preview
@Composable
private fun LogsScreenPreview() {
    AppTheme {
        LogsScreen(
            state = LogsUiState(
                exportUrl = "http://nzbcast.local/logs.txt",
                lines = listOf(
                    LogLine(seq = 0, time = "14:28:09", text = "Release Bad.Monkey.S01E01.1080p is dead: 430"),
                    LogLine(seq = 1, time = "14:28:11", text = "GET /play/abc failed"),
                ),
            ),
        )
    }
}
