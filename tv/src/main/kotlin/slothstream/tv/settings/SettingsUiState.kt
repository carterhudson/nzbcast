package slothstream.tv.settings

data class SettingsUiState(
    /** Where a phone or computer on the LAN opens the server's settings form. */
    val settingsUrl: String,
    /** Null until read, or when the box has no HDMI audio card. */
    val audio: AudioChoice? = null,
)
