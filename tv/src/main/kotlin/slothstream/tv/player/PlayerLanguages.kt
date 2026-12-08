package slothstream.tv.player

/** The server's language settings as mpv takes them: track codes (ISO 639-1 and -2) and the subtitle mode. */
data class PlayerLanguages(
    val audioCodes: List<String>,
    val subtitleCodes: List<String>,
    val subtitlesAlways: Boolean,
)
