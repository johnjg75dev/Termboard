package com.alphabitlabs.termboard.layout

import com.alphabitlabs.termboard.domain.model.CustomKey
import com.alphabitlabs.termboard.domain.model.CustomLayout
import com.alphabitlabs.termboard.domain.model.KeyAction
import com.alphabitlabs.termboard.domain.model.KeyActionType
import com.alphabitlabs.termboard.domain.model.KeyDefinition

/**
 * Turns a [CustomLayout] into the rows the Compose keyboard renders.
 *
 * Custom keys keep their own action objects; [KeyView] only needs a caption, a
 * weight and (for trackpad keys) the action type, while taps and long-presses are
 * routed back through the action objects by `KeyboardViewModel`.
 */
object CustomLayoutBuilder {

    fun build(layout: CustomLayout): List<List<KeyDefinition>> =
        layout.rows
            .filter { it.isNotEmpty() }
            .map { row -> row.map { it.toDefinition() } }

    fun CustomKey.toDefinition(): KeyDefinition = KeyDefinition(
        label = caption(),
        code = action.codeOrZero(),
        weight = weight.coerceIn(CustomLayout.MIN_WEIGHT, CustomLayout.MAX_WEIGHT),
        isModifier = action.type == KeyActionType.MODIFIER,
        outputText = action.textOrNull(),
        contentDescription = caption().ifBlank { action.type.label },
        action = action.takeIf { !it.isEmpty },
        longPressAction = longPressAction.takeIf { !it.isEmpty },
    )

    private fun KeyAction.codeOrZero(): Int = if (type == KeyActionType.KEY) value.toIntOrNull() ?: 0 else 0

    private fun KeyAction.textOrNull(): String? =
        if (type == KeyActionType.TEXT && value.isNotEmpty()) value else null

    /** Special keys offered by the key editor, with captions for the picker. */
    val specialKeys: List<Pair<Int, String>> = listOf(
        KeyCode.TAB to "Tab",
        KeyCode.ESCAPE to "Esc",
        KeyCode.ENTER to "Enter",
        KeyCode.DELETE to "Backspace",
        KeyCode.FORWARD_DELETE to "Del",
        KeyCode.SPACE to "Space",
        KeyCode.HOME to "Home",
        KeyCode.END to "End",
        KeyCode.PAGE_UP to "PgUp",
        KeyCode.PAGE_DOWN to "PgDn",
        KeyCode.INSERT to "Ins",
        KeyCode.ARROW_LEFT to "←",
        KeyCode.ARROW_RIGHT to "→",
        KeyCode.ARROW_UP to "↑",
        KeyCode.ARROW_DOWN to "↓",
        KeyCode.SELECT_ALL to "SelAll",
        KeyCode.CUT to "Cut",
        KeyCode.COPY to "Copy",
        KeyCode.PASTE to "Paste",
        KeyCode.UNDO to "Undo",
        KeyCode.REDO to "Redo",
        KeyCode.F1 to "F1",
        KeyCode.F2 to "F2",
        KeyCode.F3 to "F3",
        KeyCode.F5 to "F5",
        KeyCode.F9 to "F9",
        KeyCode.F10 to "F10",
        KeyCode.F12 to "F12",
    )

    fun captionFor(code: Int): String =
        specialKeys.firstOrNull { it.first == code }?.second ?: code.toString()
}
