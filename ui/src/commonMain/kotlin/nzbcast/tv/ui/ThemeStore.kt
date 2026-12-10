package nzbcast.tv.ui

import nzbcast.tv.data.KeyValueStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val THEME_KEY = "theme"

/** Keeps the viewer's palette on the device, in [store]: the server has no say in how the TV looks. */
class ThemeStore(
    private val store: KeyValueStore,
) {
    private val mutablePalette = MutableStateFlow(Palette.named(store.get(THEME_KEY)))
    val palette: StateFlow<Palette> = mutablePalette.asStateFlow()

    fun select(palette: Palette) {
        mutablePalette.value = palette
        store.put(
            key = THEME_KEY,
            value = palette.name,
        )
    }
}
