package slothstream.tv.player

import slothstream.tv.input.PadButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MpvRemoteTest {
    @Test
    fun triangleOpensSubtitlesMenuThenDpadAndCrossDriveIt() {
        assertEquals(
            expected = listOf(listOf<Any>("script-binding", "uosc/subtitles")),
            actual = playerCommands(button = PadButton.NORTH, menuOpen = false),
        )
        assertTrue(menuOpenAfter(button = PadButton.NORTH, menuOpen = false))
        assertEquals(
            expected = listOf(listOf<Any>("keypress", "DOWN")),
            actual = playerCommands(button = PadButton.DOWN, menuOpen = true),
        )
        assertEquals(
            expected = listOf(listOf<Any>("keypress", "ENTER")),
            actual = playerCommands(button = PadButton.CONFIRM, menuOpen = true),
        )
        assertFalse(menuOpenAfter(button = PadButton.CONFIRM, menuOpen = true))
    }

    @Test
    fun circleQuitsOnlyWhenNoMenuIsOpen() {
        assertEquals(
            expected = listOf(listOf<Any>("keypress", "ESC")),
            actual = playerCommands(button = PadButton.BACK, menuOpen = true),
        )
        assertEquals(
            expected = listOf(listOf<Any>("quit")),
            actual = playerCommands(button = PadButton.BACK, menuOpen = false),
        )
    }
}
