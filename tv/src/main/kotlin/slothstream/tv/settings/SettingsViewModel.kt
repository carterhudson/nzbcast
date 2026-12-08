package slothstream.tv.settings

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import slothstream.tv.pairing.Bluetoothctl
import slothstream.tv.ui.Palette
import slothstream.tv.ui.ThemeStore

class SettingsViewModel(
    settingsUrl: String,
    private val audioOutput: AudioOutput,
    private val bluetooth: Bluetoothctl,
    private val themeStore: ThemeStore,
    private val scope: CoroutineScope,
) {
    private val mutableState = MutableStateFlow(SettingsUiState(settingsUrl))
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
        scope.launch {
            try {
                audioOutput.select(choice)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                // pw-dump or wpctl missing; the mark below shows what is really active
            }
        }.invokeOnCompletion { refreshAudio() }
    }

    private fun refreshAudio() {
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
        scope.launch {
            val controllers = try {
                bluetooth.pairedGamepads()
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                emptyList()
            }
            mutableState.update { it.copy(controllers = controllers) }
        }
    }
}
