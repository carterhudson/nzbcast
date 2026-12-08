package slothstream.tv.player

import kotlin.test.Test
import kotlin.test.assertEquals

class LanguageArgumentsTest {
    private val english = PlayerLanguages(
        audioCodes = listOf("en", "eng"),
        subtitleCodes = listOf("en", "eng"),
        subtitlesAlways = false,
    )

    @Test
    fun defaultsWithoutASavedChoice() {
        assertEquals(listOf("--alang=en,eng"), languageArguments(anime = false, languages = english, saved = null))
        assertEquals(
            listOf("--alang=ja,jpn,en,eng", "--slang=en,eng"),
            languageArguments(anime = true, languages = english, saved = null),
        )
    }

    @Test
    fun subtitlesAlwaysAndInTheirOwnLanguage() {
        val spanishSubtitles = english.copy(subtitleCodes = listOf("es", "spa"), subtitlesAlways = true)
        assertEquals(
            listOf("--alang=en,eng", "--slang=es,spa"),
            languageArguments(anime = false, languages = spanishSubtitles, saved = null),
        )
    }

    @Test
    fun savedChoiceComesFirstAndCanTurnSubtitlesOnOrOff() {
        assertEquals(
            listOf("--alang=eng,en", "--slang=spa"),
            languageArguments(
                anime = false,
                languages = english,
                saved = TrackChoice(audioLanguage = "eng", subtitleLanguage = "spa"),
            ),
        )
        assertEquals(
            listOf("--alang=eng,ja,jpn,en", "--sid=no"),
            languageArguments(
                anime = true,
                languages = english,
                saved = TrackChoice(audioLanguage = "eng", subtitleLanguage = null),
            ),
        )
    }
}
