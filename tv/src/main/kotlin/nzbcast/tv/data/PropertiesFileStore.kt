package nzbcast.tv.data

import java.io.File
import java.util.Properties

/** A properties file of its own, such as ~/.config/nzbcast/tv.properties for the theme. */
class PropertiesFileStore(
    private val file: File,
) : KeyValueStore {
    override fun get(key: String): String? = read().getProperty(key)

    override fun put(
        key: String,
        value: String,
    ) {
        val properties = read().apply { setProperty(key, value) }
        file.parentFile.mkdirs()
        file.writer().use { properties.store(it, null) }
    }

    private fun read(): Properties = Properties().apply {
        if (file.exists()) file.reader().use { load(it) }
    }
}
