package nzbcast.tv.settings

/** The pages of Settings, in the order the list shows them. */
enum class SettingsCategory(
    val label: String,
    val title: String,
    val description: String,
) {
    CONTROLLERS(
        label = "Controllers",
        title = "Controllers",
        description = "Pair a new controller, or choose one to forget it.",
    ),
    AUDIO(
        label = "Audio",
        title = "Audio output",
        description = "How many speakers the receiver drives.",
    ),
    APPEARANCE(
        label = "Appearance",
        title = "Theme",
        description = "Changes every screen and the player controls.",
    ),
    SERVER(
        label = "Server",
        title = "Server",
        description = "Change the server's settings from a phone.",
    ),
    LOGS(
        label = "Logs",
        title = "Logs",
        description = "What the server has been doing, newest at the bottom. Keys and passwords are hidden.",
    ),
}
