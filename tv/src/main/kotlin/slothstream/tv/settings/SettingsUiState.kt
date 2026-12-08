package slothstream.tv.settings

import slothstream.tv.pairing.BluetoothDevice
import slothstream.tv.ui.Palette

data class SettingsUiState(
    /** Where a phone or computer on the LAN opens the server's settings form. */
    val settingsUrl: String,
    /** Null until read, or when the box has no HDMI audio card. */
    val audio: AudioChoice? = null,
    /** Paired controllers; empty until read, or when the box has no Bluetooth. */
    val controllers: List<BluetoothDevice> = emptyList(),
    val theme: Palette = Palette.Canopy,
)
