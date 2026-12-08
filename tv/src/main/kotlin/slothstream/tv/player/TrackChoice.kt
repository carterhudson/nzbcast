package slothstream.tv.player

/** The audio and subtitle languages playing when mpv was last asked; a null subtitle means subtitles were off. */
data class TrackChoice(
    val audioLanguage: String?,
    val subtitleLanguage: String?,
)
