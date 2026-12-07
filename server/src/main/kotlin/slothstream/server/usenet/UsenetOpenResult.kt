package slothstream.server.usenet

sealed interface UsenetOpenResult {
    /** Streams from /stream/[streamId]. */
    data class Ready(val streamId: String) : UsenetOpenResult

    /** The provider no longer has some of the release's articles; it will never play. */
    data class Dead(val reason: String) : UsenetOpenResult

    /** The provider could not be reached; says nothing about the release. */
    data class Unavailable(val reason: String) : UsenetOpenResult

    /** Packed in a way the server cannot stream (compressed RAR, for one); [reason] says how. */
    data class Unsupported(val reason: String) : UsenetOpenResult
}
