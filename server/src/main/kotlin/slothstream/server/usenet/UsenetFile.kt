package slothstream.server.usenet

/**
 * A video posted as plain articles, ready to stream. Every article but the last decodes to [partSize] bytes, as
 * posting tools split files, so a byte offset maps straight to an article.
 */
class UsenetFile(
    val name: String,
    val segments: List<NzbSegment>,
    val size: Long,
    val partSize: Int,
)
