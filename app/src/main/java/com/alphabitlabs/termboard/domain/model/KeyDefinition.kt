package com.alphabitlabs.termboard.domain.model

/**
 * A single key. Replaces Java Key + KeyInfo + Box.
 * [weight] is relative width inside its row (1f = normal key).
 * [code] is the primary code (char code or special KeyCode).
 * [outputText] when non-null is committed verbatim (snippets, clipboard).
 * [longPressText] / [longPressLabel] power the NEW long-press popup.
 */
data class KeyDefinition(
    val label: String = "",
    val code: Int = 0,
    val weight: Float = 1f,
    val isRepeatable: Boolean = false,
    val isModifier: Boolean = false,
    val outputText: String? = null,
    val onShiftLabel: String? = null,
    val onCtrlLabel: String? = null,
    val icon: KeyIcon? = null,
    val longPressOptions: List<String> = emptyList(),
    val contentDescription: String? = null,
    /** Set for keys of a user-defined layout; takes priority over [code]. */
    val action: KeyAction? = null,
    /** Second function of a user-defined key, run on long-press. */
    val longPressAction: KeyAction? = null,
) {
    val displayLabel: String get() = label
}

enum class KeyIcon {
    BACKSPACE, ENTER, SPACE, SHIFT, CTRL,
    ARROW_LEFT, ARROW_RIGHT, ARROW_UP, ARROW_DOWN,
    SELECT_ALL, CUT, COPY, PASTE, UNDO, REDO,
    SYM, CLIPBOARD, ESCAPE, TAB,
}
