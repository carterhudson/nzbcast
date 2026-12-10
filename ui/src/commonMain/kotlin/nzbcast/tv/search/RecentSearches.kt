package nzbcast.tv.search

import nzbcast.tv.data.KeyValueStore

private const val MAX_RECENT = 8

/** The last searches that led to a title, newest first, kept across restarts in [store]. */
class RecentSearches(
    private val store: KeyValueStore,
) {
    fun all(): List<String> = store
        .get(KEY)
        .orEmpty()
        .split('\n')
        .filter { it.isNotBlank() }

    /** Moves [query] to the front, dropping the oldest past [MAX_RECENT]. */
    fun add(query: String): List<String> {
        val updated = (listOf(query) + all().filterNot { it.equals(query, ignoreCase = true) }).take(MAX_RECENT)
        store.put(
            key = KEY,
            value = updated.joinToString("\n"),
        )
        return updated
    }

    private companion object {
        const val KEY = "recent"
    }
}
