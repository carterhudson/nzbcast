package nzbcast.tv.data

/** Small settings kept on the device across restarts: the JDK's preferences on the TV, localStorage in a browser. */
interface KeyValueStore {
    fun get(key: String): String?

    fun put(
        key: String,
        value: String,
    )
}
