package nzbcast.tv.moonlight


/** An app the gaming PC offers to stream. */
data class GameApp(
    val host: String,
    /** The PC's ID for the app, as its serverinfo reports the one running. */
    val id: Int,
    val name: String,
)
