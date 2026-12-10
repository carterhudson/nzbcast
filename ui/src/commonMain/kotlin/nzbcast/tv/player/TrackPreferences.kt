package nzbcast.tv.player

import nzbcast.tv.data.KeyValueStore

/**
 * The tracks last chosen for each title, so the next episode starts with the same audio and subtitles. Kept in the
 * [store] by title. Languages, not track numbers: each release numbers its own tracks.
 */
class TrackPreferences(
    private val store: KeyValueStore,
) {
    fun get(titleKey: String): TrackChoice? {
        val saved = store.get(titleKey) ?: return null
        val [audio, subtitle] = saved.split('|', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
        return TrackChoice(
            audioLanguage = audio.ifEmpty { null },
            subtitleLanguage = subtitle.ifEmpty { null },
        )
    }

    fun save(
        titleKey: String,
        choice: TrackChoice,
    ) = store.put(
        key = titleKey,
        value = "${choice.audioLanguage.orEmpty()}|${choice.subtitleLanguage.orEmpty()}",
    )
}
