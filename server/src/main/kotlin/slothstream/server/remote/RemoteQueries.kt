package slothstream.server.remote

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import slothstream.shared.RemoteQuery
import kotlin.time.Duration

/** The latest search from the phone remote page, held for the TV to pick up. */
class RemoteQueries {
    // Numbered from the clock, so a restarted server still numbers past what the TV last saw.
    private val latest = MutableStateFlow(
        RemoteQuery(
            number = System.currentTimeMillis(),
            text = "",
        ),
    )

    fun post(text: String) = latest.update {
        RemoteQuery(
            number = maxOf(it.number + 1, System.currentTimeMillis()),
            text = text,
        )
    }

    /** The latest query if it is numbered past [after], waiting up to [wait] for one; null if none came. */
    suspend fun next(
        after: Long,
        wait: Duration,
    ): RemoteQuery? = withTimeoutOrNull(wait) {
        latest.first { it.number > after }
    }
}
