package nzbcast.tv.data

import java.util.prefs.Preferences

/** A node of the JDK's user preferences (~/.java/.userPrefs on Linux), where recent searches and tracks live. */
class PreferencesStore(
    private val preferences: Preferences,
) : KeyValueStore {
    override fun get(key: String): String? = preferences.get(key, null)

    override fun put(
        key: String,
        value: String,
    ) = preferences.put(key, value)
}
