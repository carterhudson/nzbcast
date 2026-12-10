package nzbcast.tv.input

/** A button going down or coming back up. Up carries no button: any button coming up ends a held direction's repeat. */
sealed interface ButtonEvent {
    data class Down(val button: PadButton) : ButtonEvent

    data object Up : ButtonEvent
}
