package slothstream.tv.player

import kotlin.test.Test
import kotlin.test.assertEquals

class LanguageArgumentsTest {
    @Test
    fun defaultsWithoutASavedChoice() {
        assertEquals(listOf("--alang=en"), languageArguments(anime = false, language = "en", saved = null))
        assertEquals(
            listOf("--alang=ja,jpn,en", "--slang=en"),
            languageArguments(anime = true, language = "en", saved = null),
        )
    }

    @Test
    fun savedChoiceComesFirstAndCanTurnSubtitlesOnOrOff() {
        assertEquals(
            listOf("--alang=eng,en", "--slang=spa"),
            languageArguments(
                anime = false,
                language = "en",
                saved = TrackChoice(audioLanguage = "eng", subtitleLanguage = "spa"),
            ),
        )
        assertEquals(
            listOf("--alang=eng,ja,jpn,en", "--sid=no"),
            languageArguments(
                anime = true,
                language = "en",
                saved = TrackChoice(audioLanguage = "eng", subtitleLanguage = null),
            ),
        )
    }
}
