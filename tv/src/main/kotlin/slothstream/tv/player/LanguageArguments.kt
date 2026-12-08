package slothstream.tv.player

/**
 * mpv's language options. A [saved] choice for the show comes first. Otherwise audio is in the chosen language and
 * subtitles are off except forced ones (mpv.conf), or on when the settings say always; anime plays in Japanese with
 * subtitles on.
 */
internal fun languageArguments(
    anime: Boolean,
    languages: PlayerLanguages,
    saved: TrackChoice?,
): List<String> {
    val defaultAudio = if (anime) listOf("ja", "jpn") else languages.audioCodes
    val audio = (listOfNotNull(saved?.audioLanguage) + defaultAudio + languages.audioCodes).distinct()
    val subtitlesOn = anime || languages.subtitlesAlways
    val subtitleCodes = languages.subtitleCodes.joinToString(",")
    val subtitles = when {
        saved == null -> if (subtitlesOn) "--slang=$subtitleCodes" else null
        saved.subtitleLanguage != null -> "--slang=${saved.subtitleLanguage}"
        // Turned off last time, where the default would turn them on.
        subtitlesOn -> "--sid=no"
        else -> null
    }
    return listOfNotNull(
        "--alang=${audio.joinToString(",")}",
        subtitles,
    )
}
