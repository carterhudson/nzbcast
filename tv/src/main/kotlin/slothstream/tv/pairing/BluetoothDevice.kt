package slothstream.tv.pairing

data class BluetoothDevice(
    val address: String,
    val name: String,
    /** Only known for paired devices; a scan's devices leave it false. */
    val connected: Boolean = false,
)
