package nzbcast.server.browser

/** The codecs a browser said it decodes, by ffprobe's names (h264, hevc, av1, aac, opus, ...). */
data class BrowserCodecs(
    val video: Set<String>,
    val audio: Set<String>,
) {
    companion object {
        /** From the `video` and `audio` query parameters, comma-separated. */
        fun fromQuery(
            video: String?,
            audio: String?,
        ): BrowserCodecs = BrowserCodecs(
            video = video.toCodecSet(),
            audio = audio.toCodecSet(),
        )
    }
}

private fun String?.toCodecSet(): Set<String> =
    orEmpty().split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
