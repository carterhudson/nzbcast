package slothstream.tv.pairing

sealed interface PairingUiState {
    data object Searching : PairingUiState

    data class Pairing(val name: String) : PairingUiState

    data class Paired(val name: String) : PairingUiState

    data class Failed(val name: String) : PairingUiState
}
