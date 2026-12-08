package slothstream.server.sources

/**
 * The household's language settings. [audio] also picks and ranks releases. Subtitles show in [subtitles]: always
 * when [subtitlesAlways], otherwise only forced ones (signs, dialogue in another language). Anime ignores both
 * audio and the subtitle mode: it plays in Japanese with [subtitles] on.
 */
data class LanguagePreferences(
    val audio: Language,
    val subtitles: Language,
    val subtitlesAlways: Boolean,
)
