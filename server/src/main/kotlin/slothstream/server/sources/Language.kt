package slothstream.server.sources

/**
 * The language to watch in, from the SLOTHSTREAM_LANGUAGE setting. It decides which releases are kept and ranked
 * first, and which audio and subtitle tracks mpv picks ([trackCodes]: ISO 639-1 and 639-2, as files tag tracks).
 */
enum class Language(
    val label: String,
    releaseTags: String,
    val trackCodes: List<String>,
) {
    ENGLISH(
        label = "English",
        releaseTags = "ENG|ENGLISH",
        trackCodes = listOf("en", "eng"),
    ),
    FRENCH(
        label = "French",
        releaseTags = "FRENCH|TRUEFRENCH|VFF|VFQ|VFI|VF2",
        trackCodes = listOf("fr", "fre", "fra"),
    ),
    GERMAN(
        label = "German",
        releaseTags = "GERMAN",
        trackCodes = listOf("de", "ger", "deu"),
    ),
    ITALIAN(
        label = "Italian",
        releaseTags = "iTALiAN|ITA",
        trackCodes = listOf("it", "ita"),
    ),
    SPANISH(
        label = "Spanish",
        releaseTags = "SPANiSH|ESP|LATINO|CASTELLANO",
        trackCodes = listOf("es", "spa"),
    ),
    PORTUGUESE(
        label = "Portuguese",
        releaseTags = "PORTUGUESE",
        trackCodes = listOf("pt", "por"),
    ),
    DUTCH(
        label = "Dutch",
        releaseTags = "DUTCH",
        trackCodes = listOf("nl", "dut", "nld"),
    ),
    POLISH(
        label = "Polish",
        releaseTags = "POLISH",
        trackCodes = listOf("pl", "pol"),
    ),
    RUSSIAN(
        label = "Russian",
        releaseTags = "RUSSIAN|RUS",
        trackCodes = listOf("ru", "rus"),
    ),
    CZECH(
        label = "Czech",
        releaseTags = "CZECH",
        trackCodes = listOf("cs", "cze", "ces"),
    ),
    HUNGARIAN(
        label = "Hungarian",
        releaseTags = "HUNGARIAN",
        trackCodes = listOf("hu", "hun"),
    ),
    TURKISH(
        label = "Turkish",
        releaseTags = "TURKISH",
        trackCodes = listOf("tr", "tur"),
    ),
    HINDI(
        label = "Hindi",
        releaseTags = "HINDI",
        trackCodes = listOf("hi", "hin"),
    ),
    ;

    /** Matches a release name tagged as dubbed into this language. */
    val releaseTag = Regex("""(?i)\b($releaseTags)\b""")

    /** The setting's value, such as "fr". */
    val code: String get() = trackCodes.first()

    companion object {
        /** English when the setting is unset or unknown. */
        fun fromCode(code: String?): Language {
            val wanted = code
                ?.trim()
                ?.lowercase()

            return entries.firstOrNull { it.code == wanted } ?: ENGLISH
        }
    }
}
