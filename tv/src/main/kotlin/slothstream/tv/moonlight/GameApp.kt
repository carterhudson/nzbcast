package slothstream.tv.moonlight

import java.io.File

/** An app the gaming PC offers to stream, as `moonlight list` reports it. */
data class GameApp(
    val host: String,
    val name: String,
    val boxArt: File?,
)
