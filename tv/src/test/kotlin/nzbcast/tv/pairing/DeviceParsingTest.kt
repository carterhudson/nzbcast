package nzbcast.tv.pairing

import kotlin.test.Test
import kotlin.test.assertEquals

class DeviceParsingTest {
    @Test
    fun `reads address and name and skips events`() {
        val output = """
            [CHG] Device 65:18:56:5E:75:80 RSSI is nil
            Device 58:10:31:5A:6B:64 DualSense Edge Wireless Controller
            Device 60:03:08:AD:82:85 60-03-08-AD-82-85
        """.trimIndent()
        assertEquals(
            expected = listOf(
                BluetoothDevice(
                    address = "58:10:31:5A:6B:64",
                    name = "DualSense Edge Wireless Controller",
                ),
                BluetoothDevice(
                    address = "60:03:08:AD:82:85",
                    name = "60-03-08-AD-82-85",
                ),
            ),
            actual = parseDevices(output),
        )
    }
}
