package slothstream.tv.pairing

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Pairs a controller from any screen, but only on a box that has never paired one: a paired controller reconnects
 * by itself when woken, and further ones pair from Settings. [state] is null when not scanning.
 */
class BackgroundPairingViewModel(
    private val bluetooth: Bluetoothctl,
    private val scope: CoroutineScope,
) {
    private val mutableState = MutableStateFlow<PairingUiState?>(null)
    val state: StateFlow<PairingUiState?> = mutableState.asStateFlow()

    init {
        scope.launch {
            val needed = try {
                bluetooth.pairedGamepads().isEmpty()
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                false // no bluetoothctl (the Mac) or no adapter: nothing to scan with
            }
            if (!needed) return@launch
            PairingViewModel(
                bluetooth = bluetooth,
                scope = scope,
            ).state.collect { mutableState.value = it }
        }
    }
}
