package slothstream.server.usenet

/** One article of a posted file: its place in the file, its encoded size, and its message id (without brackets). */
data class NzbSegment(
    val number: Int,
    val encodedBytes: Long,
    val messageId: String,
)
