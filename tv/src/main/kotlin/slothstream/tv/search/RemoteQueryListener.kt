package slothstream.tv.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import slothstream.tv.data.ServerApi
import kotlin.time.Duration.Companion.seconds

/**
 * Waits on the server for searches typed or dictated on the phone remote page and passes each to [onQuery].
 * The query already on the server when the app starts is old, so it is skipped.
 */
@Composable
fun RemoteQueryListener(
    api: ServerApi,
    onQuery: (String) -> Unit,
) {
    val currentOnQuery by rememberUpdatedState(onQuery)

    LaunchedEffect(api) {
        var lastSeen: Long? = null
        while (true) {
            val query = try {
                api.nextRemoteQuery(after = lastSeen ?: 0)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                delay(5.seconds) // server restarting or unreachable
                continue
            } ?: continue

            if (lastSeen != null) currentOnQuery(query.text)
            lastSeen = query.number
        }
    }
}
