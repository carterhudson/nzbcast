package nzbcast.tv.pairing

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import nzbcast.tv.settings.ControllerList

/** Pairs controllers through BlueZ's bluetoothctl; the kiosk user is in the bluetooth group. */
class Bluetoothctl(private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO) : ControllerList {
    /** Controllers in pairing mode that are not paired yet, found by a scan of [seconds]. */
    suspend fun findGamepads(seconds: Int = 10): List<BluetoothDevice> {
        run("--timeout", "$seconds", "scan", "on")
        val paired = parseDevices(run("devices", "Paired")).map { it.address }.toSet()
        return parseDevices(run("devices"))
            .filter { it.address !in paired }
            .filter { it.isGamepad() }
    }

    private suspend fun BluetoothDevice.isGamepad(): Boolean = run("info", address).isGamepadInfo()

    /** Controllers BlueZ has paired before, connected or not; it keeps the list across restarts. */
    override suspend fun pairedGamepads(): List<BluetoothDevice> =
        parseDevices(run("devices", "Paired")).mapNotNull { device ->
            val info = run("info", device.address)
            if (!info.isGamepadInfo()) return@mapNotNull null
            device.copy(connected = "Connected: yes" in info)
        }

    /** Unpairs [device], so it no longer reconnects; it pairs again like a new one. */
    suspend fun forget(device: BluetoothDevice) {
        run("remove", device.address)
    }

    /** Pairs, trusts so it reconnects on its own, and connects. True once paired. */
    suspend fun pair(device: BluetoothDevice): Boolean {
        if ("Pairing successful" !in run("--timeout", "30", "pair", device.address)) return false
        run("trust", device.address)
        run("--timeout", "15", "connect", device.address) // controllers often connect themselves after pairing
        return true
    }

    private suspend fun run(vararg arguments: String): String = runInterruptible(ioDispatcher) {
        val process = ProcessBuilder("bluetoothctl", *arguments).redirectErrorStream(true).start()
        process.inputStream.bufferedReader().readText().also { process.waitFor() }
    }
}

private fun String.isGamepadInfo(): Boolean = "Icon: input-gaming" in this

private val DEVICE_LINE = Regex("""^Device ([0-9A-F:]{17}) (.+)$""", RegexOption.MULTILINE)

/** Reads `Device <address> <name>` lines from `bluetoothctl devices`. */
internal fun parseDevices(output: String): List<BluetoothDevice> = DEVICE_LINE.findAll(output).map {
    BluetoothDevice(
        address = it.groupValues[1],
        name = it.groupValues[2].trim(),
    )
}.toList()
