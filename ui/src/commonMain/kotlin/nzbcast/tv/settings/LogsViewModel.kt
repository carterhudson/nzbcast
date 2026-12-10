package nzbcast.tv.settings

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nzbcast.shared.LogLine
import nzbcast.tv.data.ServerApi
import kotlin.time.Duration.Companion.seconds

/** Follows the server's log while the Logs page is open: [scope] ends when it closes. */
class LogsViewModel(
    private val api: ServerApi,
    private val scope: CoroutineScope,
) {
    private val mutableState = MutableStateFlow(LogsUiState(exportUrl = api.logsExportUrl))
    val state: StateFlow<LogsUiState> = mutableState.asStateFlow()

    init {
        scope.launch {
            while (true) {
                refresh()
                delay(POLL_INTERVAL)
            }
        }
    }

    fun onClearClicked() {
        scope.launch {
            try {
                api.clearLogs()
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                mutableState.update { it.copy(unreachable = true) }
                return@launch
            }
            mutableState.update { it.copy(lines = emptyList()) }
        }
    }

    private suspend fun refresh() {
        val after = state.value.lines.lastOrNull()?.seq ?: -1
        val received = try {
            api.logs(after)
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
            mutableState.update { it.copy(unreachable = true) }
            return
        }
        mutableState.update {
            it.copy(
                lines = it.lines.followedBy(received),
                unreachable = false,
            )
        }
    }
}

/**
 * These lines with [received] after them. A restarted server numbers its lines from zero again and sends every line
 * it keeps, so numbers that do not follow on replace these lines instead.
 */
internal fun List<LogLine>.followedBy(received: List<LogLine>): List<LogLine> {
    val last = lastOrNull()?.seq ?: return received.takeLast(MAX_LINES)
    val restarted = received.firstOrNull()?.let { it.seq <= last } ?: false
    return (if (restarted) received else this + received).takeLast(MAX_LINES)
}

private val POLL_INTERVAL = 2.seconds

/** As many as the server keeps. */
private const val MAX_LINES = 2000
