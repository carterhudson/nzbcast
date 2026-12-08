package slothstream.tv.search

import java.util.prefs.Preferences

private const val MAX_RECENT = 8

/**
 * The last searches that led to a title, newest first, kept across restarts in the JDK's user preferences
 * (~/.java/.userPrefs on Linux).
 */
class RecentSearches(
    private val preferences: Preferences = Preferences.userRoot().node("slothstream/search"),
) {
    fun all(): List<String> = preferences
        .get(KEY, "")
        .split('\n')
        .filter { it.isNotBlank() }

    /** Moves [query] to the front, dropping the oldest past [MAX_RECENT]. */
    fun add(query: String): List<String> {
        val updated = (listOf(query) + all().filterNot { it.equals(query, ignoreCase = true) }).take(MAX_RECENT)
        preferences.put(KEY, updated.joinToString("\n"))
        return updated
    }

    private companion object {
        const val KEY = "recent"
    }
}
