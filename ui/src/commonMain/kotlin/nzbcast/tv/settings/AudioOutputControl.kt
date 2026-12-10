package nzbcast.tv.settings

/** The box's HDMI audio output. Only the TV has one; elsewhere Settings leaves out its Audio page. */
interface AudioOutputControl {
    /** Null when the box has no HDMI audio card. */
    suspend fun current(): AudioChoice?

    suspend fun select(choice: AudioChoice): Boolean
}
