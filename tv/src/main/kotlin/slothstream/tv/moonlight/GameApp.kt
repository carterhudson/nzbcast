package slothstream.tv.moonlight

import java.io.File

/** An app the gaming PC offers to stream, as `moonlight list` reports it. */
data class GameApp(
    val host: String,
    /** The PC's ID for the app, as its serverinfo reports the one running. */
    val id: Int,
    val name: String,
    val boxArt: File?,
)
