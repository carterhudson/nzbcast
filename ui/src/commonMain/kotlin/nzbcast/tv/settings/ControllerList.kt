package nzbcast.tv.settings

import nzbcast.tv.pairing.BluetoothDevice

/** The box's paired Bluetooth controllers. Only the TV has them; elsewhere Settings leaves out its Controllers page. */
fun interface ControllerList {
    suspend fun pairedGamepads(): List<BluetoothDevice>
}
