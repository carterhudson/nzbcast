package nzbcast.tv.input

import java.awt.KeyboardFocusManager
import java.awt.event.KeyEvent

/** Compose clickables treat Enter on the focused item as a click, so a synthetic Enter is a select. */
fun pressAwtEnter() {
    val owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().focusOwner ?: return
    val now = System.currentTimeMillis()
    for (id in listOf(KeyEvent.KEY_PRESSED, KeyEvent.KEY_RELEASED)) {
        owner.dispatchEvent(KeyEvent(owner, id, now, 0, KeyEvent.VK_ENTER, KeyEvent.CHAR_UNDEFINED))
    }
}
