package slothstream.tv.input

/** A button going down or coming back up. Releases carry no button: any release ends a held direction's repeat. */
internal sealed interface PadEdge {
    data class Pressed(val button: PadButton) : PadEdge

    data object Released : PadEdge
}
