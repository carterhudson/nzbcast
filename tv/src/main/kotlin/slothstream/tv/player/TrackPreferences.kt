package slothstream.tv.player

import java.util.prefs.Preferences

/**
 * The tracks last chosen for each title, so the next episode starts with the same audio and subtitles. Kept in the
 * JDK's user preferences, like recent searches. Languages, not track numbers: each release numbers its own tracks.
 */
class TrackPreferences(
    private val preferences: Preferences = Preferences.userRoot().node("slothstream/tracks"),
) {
    fun get(titleKey: String): TrackChoice? {
        val saved = preferences.get(titleKey, null) ?: return null
        val (audio, subtitle) = saved.split('|', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
        return TrackChoice(
            audioLanguage = audio.ifEmpty { null },
            subtitleLanguage = subtitle.ifEmpty { null },
        )
    }

    fun save(
        titleKey: String,
        choice: TrackChoice,
    ) = preferences.put(titleKey, "${choice.audioLanguage.orEmpty()}|${choice.subtitleLanguage.orEmpty()}")
}
