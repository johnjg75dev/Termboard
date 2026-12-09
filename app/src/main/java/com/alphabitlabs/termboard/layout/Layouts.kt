package com.alphabitlabs.termboard.layout

import com.alphabitlabs.termboard.domain.model.KeyDefinition
import com.alphabitlabs.termboard.domain.model.KeyIcon
import com.alphabitlabs.termboard.domain.model.KeyboardLayoutType
import com.alphabitlabs.termboard.domain.model.Snippet

/**
 * All keyboard layouts. Ported 1:1 from the Java Definitions class,
 * plus NEW Colemak DH + Workman layouts and a dedicated numeric layer.
 */
object Layouts {

    /**
     * The top row. [agentKey] adds the AI key in front of SYM when the in-keyboard
     * assistant is enabled; it is off for every default layout so existing rows
     * (and their tests) are unchanged.
     */
    fun topRow(topRowActions: Boolean, agentKey: Boolean = false): List<KeyDefinition> = LayoutBuilder().apply {
        row {
            escKey()
            tabKey()
            if (topRowActions) {
                key("", KeyCode.SELECT_ALL, icon = KeyIcon.SELECT_ALL)
                key("", KeyCode.CUT, icon = KeyIcon.CUT)
                key("", KeyCode.COPY, icon = KeyIcon.COPY)
                key("", KeyCode.PASTE, icon = KeyIcon.PASTE)
            } else {
                key("", KeyCode.ARROW_LEFT, icon = KeyIcon.ARROW_LEFT, isRepeatable = true)
                key("", KeyCode.ARROW_DOWN, icon = KeyIcon.ARROW_DOWN, isRepeatable = true)
                key("", KeyCode.ARROW_UP, icon = KeyIcon.ARROW_UP, isRepeatable = true)
                key("", KeyCode.ARROW_RIGHT, icon = KeyIcon.ARROW_RIGHT, isRepeatable = true)
            }
            emojiKey()
            if (agentKey) key("AI", KeyCode.AGENT, weight = 0.9f)
            symKey()
        }
    }.build().first()

    fun normalLayout(
        type: KeyboardLayoutType,
        customTop: String,
        customSecond: String,
        customBottom: String,
    ): List<List<KeyDefinition>> = LayoutBuilder().apply {
        if (customTop.isNotEmpty()) row { customTop.forEach { key(it) } }
        if (customSecond.isNotEmpty()) row { customSecond.forEach { key(it) } }
        when (type) {
            KeyboardLayoutType.QWERTY -> qwerty()
            KeyboardLayoutType.QWERTZ -> qwertz()
            KeyboardLayoutType.AZERTY -> azerty()
            KeyboardLayoutType.DVORAK -> dvorak()
            KeyboardLayoutType.COLEMAK -> colemak()
            KeyboardLayoutType.WORKMAN -> workman()
        }
        customSpaceRow(customBottom)
    }.build()

    fun symbolLayout(
        sym1: String, sym2: String, sym3: String, sym4: String,
        customBottom: String,
    ): List<List<KeyDefinition>> = LayoutBuilder().apply {
        listOf(sym1, sym2, sym3, sym4).filter { it.isNotEmpty() }
            .forEach { s -> row { s.forEach { key(it) } } }
        if (sym3.isEmpty() && sym4.isEmpty()) {
            symbolFunctionRows()
        } else {
            customSpaceRow(customBottom)
        }
    }.build()

    fun clipboardLayout(clipboardText: String?, snippets: List<Snippet>): List<List<KeyDefinition>> =
        LayoutBuilder().apply {
            row {
                key("", KeyCode.SELECT_ALL, icon = KeyIcon.SELECT_ALL)
                key("", KeyCode.CUT, icon = KeyIcon.CUT)
                key("", KeyCode.COPY, icon = KeyIcon.COPY)
                key("", KeyCode.PASTE, icon = KeyIcon.PASTE)
                key("", KeyCode.UNDO, icon = KeyIcon.UNDO)
                key("", KeyCode.REDO, icon = KeyIcon.REDO)
                key("\u27F3", KeyCode.REFRESH_CLIPBOARD)
            }
            // Clipboard content as one wide key (tap to insert)
            row {
                if (!clipboardText.isNullOrBlank()) {
                    key(clipboardText.orEmpty(), outputText = clipboardText)
                } else {
                    key("Nothing copied", outputText = "")
                }
            }
            // Snippets, two per row (NEW: unlimited, user-managed)
            snippets.chunked(2).forEach { pair ->
                row { pair.forEach { key(it.body, outputText = it.body) } }
            }
        }.build()

    fun numericLayout(): List<List<KeyDefinition>> = LayoutBuilder().apply {
        row { key('7'); key('8'); key('9'); key("", KeyCode.DELETE, icon = KeyIcon.BACKSPACE, isRepeatable = true) }
        row { key('4'); key('5'); key('6'); key("", KeyCode.ENTER, icon = KeyIcon.ENTER) }
        row { key('1'); key('2'); key('3'); key('.', weight = 1f) }
        row { key('0', weight = 2f); key(',', weight = 1f); key("", KeyCode.ENTER, icon = KeyIcon.ENTER) }
    }.build()

    /**
     * Emoji layer: a recently-used row on top (when there is one), the emoji
     * grid, and a control row that keeps backspace/space/enter reachable so
     * typing never has to leave the layer.
     *
     * Every emoji is one [KeyDefinition] whose [KeyDefinition.outputText] is the
     * character itself, so it travels through `commitText` like a snippet.
     */
    fun emojiLayout(recent: List<String> = emptyList()): List<List<KeyDefinition>> =
        LayoutBuilder().apply {
            if (recent.isNotEmpty()) {
                row { recent.take(EMOJI_PER_ROW).forEach { key(it, outputText = it) } }
            }
            EMOJI_ROWS.forEach { line ->
                row { line.forEach { key(it, outputText = it) } }
            }
            row {
                key("ABC", KeyCode.ALPHA, weight = 1.6f)
                key("", KeyCode.DELETE, weight = 1.2f, icon = KeyIcon.BACKSPACE, isRepeatable = true)
                spaceKey(weight = 3f)
                enterKey()
            }
        }.build()

    // -- alphabetic layouts -------------------------------------------------

    private fun LayoutBuilder.qwerty() {
        row { "qwertyuiop".forEach { key(it) } }
        row { "asdfghjkl".forEach { key(it) } }
        row { shiftKey(); "zxcvbnm".forEach { key(it) }; backspaceKey() }
    }

    private fun LayoutBuilder.qwertz() {
        row { "qwertzuiop".forEach { key(it) } }
        row { "asdfghjkl".forEach { key(it) } }
        row { shiftKey(); "yxcvbnm".forEach { key(it) }; backspaceKey() }
    }

    private fun LayoutBuilder.azerty() {
        row { "azertyuiop".forEach { key(it) } }
        row { "qsdfghjklm".forEach { key(it) } }
        row {
            shiftKey(); "wxcvbn".forEach { key(it) }
            key('!', weight = 0.9f); key('?', weight = 0.9f); backspaceKey()
        }
    }

    private fun LayoutBuilder.dvorak() {
        row { "' ,.pyfgcrl".filter { it != ' ' }.forEach { key(it) } }
        row { "aoeuidhtns".forEach { key(it) } }
        row { shiftKey(); "qjkxbmwvz".forEach { key(it) }; backspaceKey() }
    }

    private fun LayoutBuilder.colemak() {
        row { "qwfpgjluy;".forEach { key(it) } }
        row { "arstdhneio".forEach { key(it) } }
        row { shiftKey(); "zxcvbkm".forEach { key(it) }; backspaceKey() }
    }

    private fun LayoutBuilder.workman() {
        row { "qdrwbjfup;".forEach { key(it) } }
        row { "ashtgyneoi".forEach { key(it) } }
        row { shiftKey(); "zxmcvkl".forEach { key(it) }; backspaceKey() }
    }

    // -- shared rows --------------------------------------------------------

    private fun LayoutBuilder.symbolFunctionRows() {
        row {
            key("Home", KeyCode.HOME); key("End", KeyCode.END)
            key("Ins", KeyCode.INSERT)
            key("Del", KeyCode.FORWARD_DELETE)
            key("PgUp", KeyCode.PAGE_UP); key("PgDn", KeyCode.PAGE_DOWN)
        }
        row {
            shiftKey()
            key("F1", KeyCode.F1); key("F2", KeyCode.F2); key("F3", KeyCode.F3)
            key("F4", KeyCode.F4); key("F5", KeyCode.F5); key("F6", KeyCode.F6)
            key("F7", KeyCode.F7); backspaceKey()
        }
        row {
            ctrlKey()
            key("F8", KeyCode.F8); key("F9", KeyCode.F9); key("F10", KeyCode.F10)
            spaceKey(weight = 2f)
            key("F11", KeyCode.F11); key("F12", KeyCode.F12); enterKey()
        }
    }

    private fun LayoutBuilder.customSpaceRow(symbols: String) {
        row {
            ctrlKey()
            val chars = symbols.toCharArray()
            val half = (chars.size + 1) / 2
            for (i in 0 until half) key(chars[i], weight = 0.7f)
            spaceKey(weight = 2f)
            for (i in half until chars.size) key(chars[i], weight = 0.7f)
            enterKey()
        }
    }

    /** How many emoji fit on the recent row (and how many are remembered). */
    const val EMOJI_PER_ROW = 8

    /**
     * Emoji are kept as whole strings, never as `Char`s: many of them are
     * surrogate pairs, and splitting on [String.forEach] would corrupt them.
     */
    private val EMOJI_ROWS: List<List<String>> = listOf(
        listOf("😀", "😃", "😄", "😁", "😆", "😅", "😂", "🙂"),
        listOf("😉", "😊", "😎", "😍", "🤔", "😇", "🙃", "😴"),
        listOf("👍", "👎", "👏", "🙏", "💪", "🤝", "✌", "🫡"),
        listOf("❤", "🧡", "💚", "💙", "💜", "🖤", "⭐", "🎉"),
        listOf("🔥", "💯", "✅", "❌", "⚠", "💡", "🚀", "⏳"),
    )
}
