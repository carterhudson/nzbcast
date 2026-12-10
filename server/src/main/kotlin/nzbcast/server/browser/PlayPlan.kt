package nzbcast.server.browser

/** How a release reaches a browser: as it is, or through ffmpeg. */
sealed interface PlayPlan {
    /** An MP4 the browser plays as it is, from /stream/{id}, seeking with HTTP ranges. */
    data object Direct : PlayPlan

    /** Repackaged as fragmented MP4 by ffmpeg, copying each stream the browser can decode and encoding the rest. */
    data class Convert(
        val video: MediaTrack,
        val audio: MediaTrack?,
        val copyVideo: Boolean,
        val copyAudio: Boolean,
    ) : PlayPlan
}

/** The cheapest plan the browser can play, with the first audio track in [audioLanguages], else the first one. */
fun planFor(
    media: ProbedMedia,
    codecs: BrowserCodecs,
    audioLanguages: List<String>,
): PlayPlan {
    val audio = media.audio.firstOrNull { it.language in audioLanguages } ?: media.audio.firstOrNull()
    val copyVideo = media.video.codec in codecs.video && !(media.video.codec == "h264" && media.video.highBitDepth)
    val copyAudio = audio == null || audio.codec in codecs.audio
    // ponytail: Direct ignores the audio language, so an MP4 whose first track is not the preferred one plays it
    // anyway; convert with copied streams if that ever matters.
    if ("mp4" in media.container.split(',') && copyVideo && copyAudio) return PlayPlan.Direct
    return PlayPlan.Convert(
        video = media.video,
        audio = audio,
        copyVideo = copyVideo,
        copyAudio = copyAudio,
    )
}
