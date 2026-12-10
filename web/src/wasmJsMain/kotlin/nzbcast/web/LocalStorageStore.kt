package nzbcast.web

import kotlinx.browser.localStorage
import nzbcast.tv.data.KeyValueStore

/** The browser's localStorage, each key under [prefix] so stores do not collide. */
class LocalStorageStore(
    private val prefix: String,
) : KeyValueStore {
    override fun get(key: String): String? = localStorage.getItem(prefix + key)

    override fun put(
        key: String,
        value: String,
    ) = localStorage.setItem(prefix + key, value)
}
