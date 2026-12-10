package nzbcast.tv.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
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
fun LogsScreen(
    modifier: Modifier,
    state: LogsUiState,
    onClearClicked: () -> Unit,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExportLog(url = state.exportUrl)
            TvButton(
                text = "Clear the log",
                onClick = onClearClicked,
            )
        }
        if (state.unreachable) {
            Text(
                text = "The server is not answering. These are the lines from before.",
                style = MaterialTheme.typography.bodyLarge,
                color = AppColors.Muted,
            )
        }
        LogLines(
            modifier = Modifier.weight(1f),
            lines = state.lines,
        )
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

/** The lines, newest at the bottom. It follows new lines until one is focused to read back; Left leaves. */
@Composable
private fun LogLines(
    modifier: Modifier,
    lines: List<LogLine>,
) {
    val listState = rememberLazyListState()
    // A focused line means the viewer is reading back; with none, the list keeps the newest line in view.
    var reading by remember { mutableStateOf(false) }
    LaunchedEffect(lines.lastOrNull()?.seq, reading) {
        if (!reading && lines.isNotEmpty()) listState.scrollToItem(lines.lastIndex)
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
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(AppColors.Raised)
            .onFocusChanged { reading = it.hasFocus }
            // Up from the oldest line stays put, so the wheel cannot carry focus off to another Settings page.
            .focusProperties { onExit = { if (requestedFocusDirection == FocusDirection.Up) cancelFocusChange() } },
        state = listState,
        contentPadding = PaddingValues(vertical = 8.dp),
    ) {
        items(
            items = lines,
            key = { it.seq },
        ) { line -> LogRow(line) }
    }
}

/** One line, focusable so the D-pad scrolls through them; a click focuses it, so the mouse wheel goes on from it. */
@Composable
private fun LogRow(line: LogLine) {
    var focused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .pointerInput(Unit) { detectTapGestures { focusRequester.requestFocus() } }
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
            modifier = Modifier,
            onClearClicked = {},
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
