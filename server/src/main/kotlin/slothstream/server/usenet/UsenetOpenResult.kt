package slothstream.server.usenet

sealed interface UsenetOpenResult {
    /** Streams from /stream/[streamId]. */
    data class Ready(val streamId: String) : UsenetOpenResult

    /** The release will never play: articles are missing, or it is packed in a way that cannot stream. */
    data class Dead(val reason: String) : UsenetOpenResult

    /** The provider could not be reached; says nothing about the release. */
    data class Unavailable(val reason: String) : UsenetOpenResult
}
