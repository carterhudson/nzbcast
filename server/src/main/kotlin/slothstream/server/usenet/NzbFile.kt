package slothstream.server.usenet

/** One posted file and its articles in order. [name] comes from the quoted part of the subject, if any. */
data class NzbFile(
    val name: String,
    val segments: List<NzbSegment>,
)
