package slothstream.tv.settings

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import slothstream.tv.pairing.BluetoothDevice
import slothstream.tv.pairing.Bluetoothctl

/** Unpairs [device] once the viewer confirms; Settings lists what is left when the dialog closes. */
class ForgetControllerViewModel(
    private val device: BluetoothDevice,
    private val bluetooth: Bluetoothctl,
    private val scope: CoroutineScope,
) {
    sealed interface Effect {
        data object Close : Effect
    }

    private val effectChannel = Channel<Any>(Channel.BUFFERED)
    val effects: Flow<Any> = effectChannel.receiveAsFlow()

    fun onForgetClicked() {
        scope.launch {
            try {
                bluetooth.forget(device)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                // bluetoothctl missing; Settings still lists the controller, which says it was not forgotten
            }
            effectChannel.send(Effect.Close)
        }
    }
}
