package slothstream.server.usenet

/** One decoded article: [data] belongs at [offset] (0-based) in a file of [fileSize] bytes. */
class YencPart(
    val offset: Long,
    val fileSize: Long,
    val data: ByteArray,
)
