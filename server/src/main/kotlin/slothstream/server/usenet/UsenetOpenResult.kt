package slothstream.server.usenet

sealed interface UsenetOpenResult {
    /** Streams from /stream/[streamId]. */
    data class Ready(val streamId: String) : UsenetOpenResult

    /** The provider no longer has some of the release's articles; it will never play. */
    data class Dead(val reason: String) : UsenetOpenResult

    /** The provider could not be reached; says nothing about the release. */
    data class Unavailable(val reason: String) : UsenetOpenResult

    /** Not a plain video (RAR volumes, for one), which the server cannot stream yet. */
    data object Unsupported : UsenetOpenResult
}
