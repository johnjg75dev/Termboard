package com.alphabitlabs.termboard.ime

import android.view.KeyEvent
import android.view.inputmethod.InputConnection
import com.alphabitlabs.termboard.domain.model.KeyDefinition
import com.alphabitlabs.termboard.domain.model.ModifierState
import com.alphabitlabs.termboard.layout.KeyCode

/**
 * Translates key presses into InputConnection calls.
 * Ported from the old CodeBoardIME.onKey, same key codes and behaviour,
 * plus NEW auto-pairing for brackets/quotes.
 *
 * Pure enough to unit test with a fake InputConnection.
 */
class InputConnectionHandler(var autoPairBrackets: Boolean = true) {

    private val pairs: Map<Char, Char> = mapOf(
        '(' to ')', '[' to ']', '{' to '}', '<' to '>',
        '"' to '"', '\'' to '\'', '`' to '`',
    )
    private val closers: Set<Char> = pairs.values.toSet()

    /**
     * Sends [key] and returns the modifier state after the press.
     *
     * Modifier bookkeeping is independent of [ic]: a one-shot Shift/Ctrl is
     * always consumed by a printable key, even when the IME has no live
     * connection (e.g. the editor was closed mid-gesture).
     */
    fun sendKey(ic: InputConnection?, key: KeyDefinition, mods: ModifierState): ModifierState {
        // Modifier keys never consume themselves; the ViewModel toggles them.
        if (key.code == KeyCode.SHIFT || key.code == KeyCode.CTRL) return mods
        if (ic == null) return mods.consumeShift().consumeCtrl()
        key.outputText?.let { text ->
            if (text.isNotEmpty()) commitText(ic, text)
            return mods.consumeShift().consumeCtrl()
        }
        val code = key.code
        when (code) {
            KeyCode.SELECT_ALL -> ic.performContextMenuAction(android.R.id.selectAll)
            KeyCode.CUT -> ic.performContextMenuAction(android.R.id.cut)
            KeyCode.COPY -> ic.performContextMenuAction(android.R.id.copy)
            KeyCode.PASTE -> ic.performContextMenuAction(android.R.id.paste)
            KeyCode.UNDO -> ic.performContextMenuAction(android.R.id.undo)
            KeyCode.REDO -> ic.performContextMenuAction(android.R.id.redo)
            else -> {
                val keyEventCode = specialKeyEventCode(code)
                if (keyEventCode != 0) {
                    sendDownUp(ic, keyEventCode, keyEventMeta(mods))
                } else if (code == KeyCode.SPACE) {
                    ic.commitText(" ", 1)
                } else {
                    commitCharacter(ic, code, mods)
                }
            }
        }
        return mods.consumeShift().consumeCtrl()
    }

    fun commitText(ic: InputConnection?, text: String) {
        if (ic == null || text.isEmpty()) return
        ic.commitText(text, 1)
    }

    /**
     * Backspace that also removes the matching half of an auto-inserted pair,
     * e.g. cursor between "()" + backspace deletes both characters.
     */
    fun delete(ic: InputConnection?) {
        if (ic == null) return
        if (autoPairBrackets) {
            val before = ic.getTextBeforeCursor(1, 0)?.toString().orEmpty()
            val after = ic.getTextAfterCursor(1, 0)?.toString().orEmpty()
            if (before.length == 1 && after.length == 1) {
                val open = before[0]
                val closed = pairs[open]
                if (closed != null && closed == after[0]) {
                    ic.deleteSurroundingText(1, 1)
                    return
                }
            }
        }
        sendDownUp(ic, KeyEvent.KEYCODE_DEL, 0)
    }

    private fun commitCharacter(ic: InputConnection, code: Int, mods: ModifierState) {
        val ch = code.toChar()
        val text = if (mods.shift) ch.uppercaseChar().toString() else ch.toString()
        // Ctrl + letter must stay a key event so Ctrl+C / Ctrl+D reach terminals.
        if (mods.ctrl && ch.isLetter()) {
            sendDownUp(ic, KeyEvent.KEYCODE_A + (ch.lowercaseChar() - 'a'), KeyEvent.META_CTRL_ON)
            return
        }
        if (!autoPairBrackets || text.length != 1) {
            ic.commitText(text, 1)
            return
        }
        val closing = pairs[ch]
        if (closing != null && closing != ch) {
            ic.commitText("$ch$closing", 2)
            sendDownUp(ic, KeyEvent.KEYCODE_DPAD_LEFT, 0)
            return
        }
        if (ch in closers) {
            // Skip over an auto-inserted closer instead of duplicating it.
            val next = ic.getTextAfterCursor(1, 0)?.toString().orEmpty()
            if (next == text) {
                sendDownUp(ic, KeyEvent.KEYCODE_DPAD_RIGHT, 0)
                return
            }
        }
        ic.commitText(text, 1)
    }

    private fun sendDownUp(ic: InputConnection, keyCode: Int, meta: Int) {
        val now = android.os.SystemClock.uptimeMillis()
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, meta))
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0, meta))
    }

    private fun keyEventMeta(mods: ModifierState): Int {
        var meta = 0
        if (mods.shift) meta = meta or KeyEvent.META_SHIFT_ON
        if (mods.ctrl) meta = meta or KeyEvent.META_CTRL_ON
        return meta
    }

    /** Maps a special key code to its [KeyEvent] code, or 0 for printable keys. */
    fun specialKeyEventCode(code: Int): Int = when (code) {
        KeyCode.TAB -> KeyEvent.KEYCODE_TAB
        KeyCode.ESCAPE -> KeyEvent.KEYCODE_ESCAPE
        KeyCode.ENTER -> KeyEvent.KEYCODE_ENTER
        KeyCode.DELETE -> KeyEvent.KEYCODE_DEL
        KeyCode.F1 -> KeyEvent.KEYCODE_F1
        KeyCode.F2 -> KeyEvent.KEYCODE_F2
        KeyCode.F3 -> KeyEvent.KEYCODE_F3
        KeyCode.F4 -> KeyEvent.KEYCODE_F4
        KeyCode.F5 -> KeyEvent.KEYCODE_F5
        KeyCode.F6 -> KeyEvent.KEYCODE_F6
        KeyCode.F7 -> KeyEvent.KEYCODE_F7
        KeyCode.F8 -> KeyEvent.KEYCODE_F8
        KeyCode.F9 -> KeyEvent.KEYCODE_F9
        KeyCode.F10 -> KeyEvent.KEYCODE_F10
        KeyCode.F11 -> KeyEvent.KEYCODE_F11
        KeyCode.F12 -> KeyEvent.KEYCODE_F12
        KeyCode.HOME -> KeyEvent.KEYCODE_MOVE_HOME
        KeyCode.END -> KeyEvent.KEYCODE_MOVE_END
        KeyCode.INSERT -> KeyEvent.KEYCODE_INSERT
        KeyCode.FORWARD_DELETE -> KeyEvent.KEYCODE_FORWARD_DEL
        KeyCode.PAGE_UP -> KeyEvent.KEYCODE_PAGE_UP
        KeyCode.PAGE_DOWN -> KeyEvent.KEYCODE_PAGE_DOWN
        KeyCode.ARROW_LEFT -> KeyEvent.KEYCODE_DPAD_LEFT
        KeyCode.ARROW_DOWN -> KeyEvent.KEYCODE_DPAD_DOWN
        KeyCode.ARROW_UP -> KeyEvent.KEYCODE_DPAD_UP
        KeyCode.ARROW_RIGHT -> KeyEvent.KEYCODE_DPAD_RIGHT
        else -> 0
    }
}
