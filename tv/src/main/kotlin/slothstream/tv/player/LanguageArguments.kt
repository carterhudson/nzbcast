package slothstream.tv.player

/**
 * mpv's language options. Audio prefers the [saved] language, then the server's [language] (Japanese first for
 * anime). Subtitles follow [saved] when there is one; otherwise they stay off (mpv.conf) except forced ones, and
 * anime gets subtitles in [language].
 */
internal fun languageArguments(
    anime: Boolean,
    language: String,
    saved: TrackChoice?,
): List<String> {
    val audio = listOfNotNull(saved?.audioLanguage) + if (anime) listOf("ja", "jpn", language) else listOf(language)
    val subtitles = when {
        saved == null -> if (anime) "--slang=$language" else null
        saved.subtitleLanguage != null -> "--slang=${saved.subtitleLanguage}"
        // Turned off last time; only anime turns them on by default.
        anime -> "--sid=no"
        else -> null
    }
    return listOfNotNull(
        "--alang=${audio.joinToString(",")}",
        subtitles,
    )
}
