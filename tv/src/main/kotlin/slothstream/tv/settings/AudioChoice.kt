package slothstream.tv.settings

/** HDMI layouts the receiver can take, by PipeWire profile name. */
enum class AudioChoice(
    val profile: String,
    val label: String,
) {
    STEREO("output:hdmi-stereo", "Stereo"),
    SURROUND_51("output:hdmi-surround", "5.1"),
    SURROUND_71("output:hdmi-surround71", "7.1"),
}
