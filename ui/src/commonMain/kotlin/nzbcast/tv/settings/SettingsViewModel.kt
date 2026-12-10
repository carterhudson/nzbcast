package nzbcast.tv.settings

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nzbcast.tv.ui.Palette
import nzbcast.tv.ui.ThemeStore

class SettingsViewModel(
    settingsUrl: String,
    /** Null where there is no box audio to switch, which hides the Audio page. */
    private val audioOutput: AudioOutputControl?,
    /** Null where there are no box controllers, which hides the Controllers page. */
    private val controllerList: ControllerList?,
    private val themeStore: ThemeStore,
    private val scope: CoroutineScope,
) {
    private val mutableState = MutableStateFlow(
        SettingsUiState(
            settingsUrl = settingsUrl,
            categories = SettingsCategory.entries.filter {
                when (it) {
                    SettingsCategory.CONTROLLERS -> controllerList != null
                    SettingsCategory.AUDIO -> audioOutput != null
                    SettingsCategory.APPEARANCE, SettingsCategory.SERVER, SettingsCategory.LOGS -> true
                }
            },
        ),
    )
    val state: StateFlow<SettingsUiState> = mutableState.asStateFlow()

    init {
        refreshAudio()
        refreshControllers()
        scope.launch {
            themeStore.palette.collect { theme -> mutableState.update { it.copy(theme = theme) } }
        }
    }

    fun onThemeClicked(theme: Palette) {
        themeStore.select(theme)
    }

    fun onAudioClicked(choice: AudioChoice) {
        val audioOutput = audioOutput ?: return
        scope.launch {
            try {
                val _ = audioOutput.select(choice)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                // pw-dump or wpctl missing; the mark below shows what is really active
            }
        }.invokeOnCompletion { refreshAudio() }
    }

    private fun refreshAudio() {
        val audioOutput = audioOutput ?: return
        scope.launch {
            val current = try {
                audioOutput.current()
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                null
            }
            mutableState.update { it.copy(audio = current) }
        }
    }

    private fun refreshControllers() {
        val controllerList = controllerList ?: return
        scope.launch {
            val controllers = try {
                controllerList.pairedGamepads()
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                emptyList()
            }
            mutableState.update { it.copy(controllers = controllers) }
        }
    }
}
