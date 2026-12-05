package com.alphabitlabs.termboard.ime

import android.view.KeyEvent
import com.alphabitlabs.termboard.domain.model.KeyDefinition
import com.alphabitlabs.termboard.domain.model.ModifierState
import com.alphabitlabs.termboard.layout.KeyCode
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class InputConnectionHandlerTest {

    private val handler = InputConnectionHandler(autoPairBrackets = true)

    @Test
    fun `special codes map to android key events`() {
        assertThat(handler.specialKeyEventCode(KeyCode.ESCAPE)).isEqualTo(KeyEvent.KEYCODE_ESCAPE)
        assertThat(handler.specialKeyEventCode(KeyCode.TAB)).isEqualTo(KeyEvent.KEYCODE_TAB)
        assertThat(handler.specialKeyEventCode(KeyCode.ENTER)).isEqualTo(KeyEvent.KEYCODE_ENTER)
        assertThat(handler.specialKeyEventCode(KeyCode.F1)).isEqualTo(KeyEvent.KEYCODE_F1)
        assertThat(handler.specialKeyEventCode(KeyCode.F12)).isEqualTo(KeyEvent.KEYCODE_F12)
        assertThat(handler.specialKeyEventCode(KeyCode.HOME)).isEqualTo(KeyEvent.KEYCODE_MOVE_HOME)
        assertThat(handler.specialKeyEventCode(KeyCode.END)).isEqualTo(KeyEvent.KEYCODE_MOVE_END)
        assertThat(handler.specialKeyEventCode(KeyCode.PAGE_UP)).isEqualTo(KeyEvent.KEYCODE_PAGE_UP)
        assertThat(handler.specialKeyEventCode(KeyCode.ARROW_RIGHT)).isEqualTo(KeyEvent.KEYCODE_DPAD_RIGHT)
    }

    @Test
    fun `printable letters are not special`() {
        assertThat(handler.specialKeyEventCode('a'.code)).isEqualTo(0)
        assertThat(handler.specialKeyEventCode(KeyCode.SPACE)).isEqualTo(0)
    }

    @Test
    fun `shift is consumed after a normal key`() {
        val after = handler.sendKey(null, KeyDefinition(label = "a", code = 'a'.code), ModifierState(shift = true))
        assertThat(after.shift).isFalse()
    }

    @Test
    fun `shift lock survives a key press`() {
        val after = handler.sendKey(
            null,
            KeyDefinition(label = "a", code = 'a'.code),
            ModifierState(shift = true, shiftLock = true),
        )
        assertThat(after.shift).isTrue()
    }

    @Test
    fun `ctrl lock survives a key press`() {
        val after = handler.sendKey(
            null,
            KeyDefinition(label = "c", code = 'c'.code),
            ModifierState(ctrl = true, ctrlLock = true),
        )
        assertThat(after.ctrl).isTrue()
    }

    @Test
    fun `modifier keys return the state unchanged`() {
        val shift = KeyDefinition(label = "Shft", code = KeyCode.SHIFT)
        val state = ModifierState(shift = true)
        assertThat(handler.sendKey(null, shift, state)).isEqualTo(state)
    }

    @Test
    fun `null input connection still consumes one-shot modifiers`() {
        val after = handler.sendKey(
            null,
            KeyDefinition(label = "a", code = 'a'.code),
            ModifierState(shift = true),
        )
        assertThat(after.shift).isFalse()
    }

    @Test
    fun `null input connection leaves locked modifiers alone`() {
        val after = handler.sendKey(
            null,
            KeyDefinition(label = "a", code = 'a'.code),
            ModifierState(shift = true, shiftLock = true),
        )
        assertThat(after.shift).isTrue()
    }

    @Test
    fun `auto pairing can be turned off`() {
        val off = InputConnectionHandler(autoPairBrackets = false)
        assertThat(off.specialKeyEventCode('('.code)).isEqualTo(0)
        off.autoPairBrackets = true
        assertThat(off.autoPairBrackets).isTrue()
    }
}
