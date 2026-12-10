package nzbcast.tv.settings

import nzbcast.shared.LogLine

data class LogsUiState(
    /** Where a phone or browser downloads the log as a text file. */
    val exportUrl: String,
    /** Oldest first. */
    val lines: List<LogLine> = emptyList(),
    /** True while the server does not answer; [lines] then still shows what came before. */
    val unreachable: Boolean = false,
)
