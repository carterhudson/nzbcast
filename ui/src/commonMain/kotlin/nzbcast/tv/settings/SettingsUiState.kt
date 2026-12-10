package nzbcast.tv.settings

import nzbcast.tv.pairing.BluetoothDevice
import nzbcast.tv.ui.Palette

data class SettingsUiState(
    /** Where a phone or computer on the LAN opens the server's settings form. */
    val settingsUrl: String,
    /** The pages this device has, in list order. */
    val categories: List<SettingsCategory> = SettingsCategory.entries,
    /** Null until read, or when the box has no HDMI audio card. */
    val audio: AudioChoice? = null,
    /** Paired controllers; empty until read, or when the box has no Bluetooth. */
    val controllers: List<BluetoothDevice> = emptyList(),
    val theme: Palette = Palette.Canopy,
)
