package slothstream.server.usenet

/** A video ready to stream: its [pieces], in order, add up to [size] bytes. */
class UsenetFile(
    val name: String,
    val size: Long,
    val pieces: List<VideoPiece>,
)
