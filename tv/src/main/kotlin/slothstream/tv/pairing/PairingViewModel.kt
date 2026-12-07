package slothstream.tv.pairing

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

/**
 * Scans for controllers in pairing mode and pairs the first one found, with no button press: the screen shows
 * when no controller works. Runs until [scope] ends, so further controllers pair too.
 */
class PairingViewModel(
    private val bluetooth: Bluetoothctl,
    private val scope: CoroutineScope,
) {
    private val mutableState = MutableStateFlow<PairingUiState>(PairingUiState.Searching)
    val state: StateFlow<PairingUiState> = mutableState.asStateFlow()

    init {
        scope.launch {
            while (isActive) {
                val gamepad = try {
                    bluetooth.findGamepads().firstOrNull()
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    delay(5.seconds) // bluetoothctl missing or the adapter is off; keep trying
                    null
                } ?: continue
                mutableState.value = PairingUiState.Pairing(gamepad.name)
                val paired = try {
                    bluetooth.pair(gamepad)
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    false
                }
                mutableState.value = if (paired) {
                    PairingUiState.Paired(gamepad.name)
                } else {
                    PairingUiState.Failed(gamepad.name)
                }
            }
        }
    }
}
