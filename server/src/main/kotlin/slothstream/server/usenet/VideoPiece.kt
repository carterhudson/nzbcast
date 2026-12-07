package slothstream.server.usenet

/** [length] bytes of the video, stored at [offset] in [file]. A plain post is one piece; a RAR set, one per volume. */
class VideoPiece(
    val file: PostedFile,
    val offset: Long,
    val length: Long,
)
