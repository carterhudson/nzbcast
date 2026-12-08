package slothstream.tv.ui

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.Properties

private const val THEME_KEY = "theme"

/** Keeps the viewer's palette on the box, in a file of its own: the server has no say in how the TV looks. */
class ThemeStore(
    private val file: File = File(System.getProperty("user.home"), ".config/slothstream/tv.properties"),
) {
    private val mutablePalette = MutableStateFlow(Palette.named(read().getProperty(THEME_KEY)))
    val palette: StateFlow<Palette> = mutablePalette.asStateFlow()

    fun select(palette: Palette) {
        mutablePalette.value = palette
        val properties = read().apply { setProperty(THEME_KEY, palette.name) }
        file.parentFile.mkdirs()
        file.writer().use { properties.store(it, null) }
    }

    private fun read(): Properties = Properties().apply {
        if (file.exists()) file.reader().use { load(it) }
    }
}
