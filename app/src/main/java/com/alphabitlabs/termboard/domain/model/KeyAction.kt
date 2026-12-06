package com.alphabitlabs.termboard.domain.model

/**
 * What a user-defined key does when it is pressed.
 *
 * Custom layouts are stored as text (see `CustomLayoutCodec`), so every type has
 * a stable [id] that survives renames of the enum constant.
 */
enum class KeyActionType(val id: String, val label: String) {
    NONE("none", "Nothing"),
    TEXT("text", "Text"),
    KEY("key", "Special key"),
    MODIFIER("modifier", "Modifier"),
    MACRO("macro", "Macro"),
    NEXT_LAYOUT("next_layout", "Next layout"),
    PREV_LAYOUT("prev_layout", "Previous layout"),
    TOUCHPAD("touchpad", "Trackpad");

    /** True for actions that make the key render as a trackpad instead of a button. */
    val isTouchpad: Boolean get() = this == TOUCHPAD

    companion object {
        fun fromId(id: String): KeyActionType = entries.firstOrNull { it.id == id } ?: NONE

        /** Order used by the key editor; touchpad sits with the button actions. */
        val editorOrder: List<KeyActionType> = listOf(
            TEXT, KEY, MODIFIER, MACRO, TOUCHPAD, NEXT_LAYOUT, PREV_LAYOUT, NONE,
        )
    }
}

/** One instruction inside a recorded macro. */
enum class MacroStepKind(val id: String, val label: String) {
    TEXT("text", "Text"),
    KEY("key", "Key"),
    PAUSE("pause", "Pause");

    companion object {
        fun fromId(id: String): MacroStepKind = entries.firstOrNull { it.id == id } ?: TEXT
    }
}

/**
 * A recorded macro step. `TEXT` commits [value], `KEY` sends the special key code
 * in [value] (that is how cursor movements such as the arrow keys are recorded),
 * and `PAUSE` just waits for [delayMs].
 */
data class MacroStep(
    val kind: MacroStepKind = MacroStepKind.TEXT,
    val value: String = "",
    val delayMs: Int = 0,
) {
    companion object {
        /** Longest delay a recorded step may carry, so a replay never feels stuck. */
        const val MAX_DELAY_MS = 2000
    }
}

/** A named, reusable key sequence recorded in the macro studio. */
data class Macro(
    val id: String,
    val name: String,
    val steps: List<MacroStep> = emptyList(),
) {
    companion object {
        fun newId(): String = "macro_" + java.util.UUID.randomUUID().toString().replace("-", "").take(10)
    }
}

/**
 * The action bound to a custom key (or to its long-press).
 *
 * [value] carries `TEXT` text, the `Int` code for `KEY`, `"shift"`/`"ctrl"` for
 * `MODIFIER` and the macro id for `MACRO`.
 */
data class KeyAction(
    val type: KeyActionType = KeyActionType.NONE,
    val value: String = "",
) {
    /** True when the action would do nothing, i.e. the key is unassigned. */
    val isEmpty: Boolean
        get() = type == KeyActionType.NONE ||
            (value.isEmpty() && type in VALUE_REQUIRED)

    companion object {
        /** Actions that need a [value] to be meaningful in the editor. */
        private val VALUE_REQUIRED = setOf(
            KeyActionType.TEXT, KeyActionType.KEY, KeyActionType.MODIFIER, KeyActionType.MACRO,
        )

        val None = KeyAction()

        fun text(value: String) = KeyAction(KeyActionType.TEXT, value)

        fun key(code: Int) = KeyAction(KeyActionType.KEY, code.toString())

        fun macro(id: String) = KeyAction(KeyActionType.MACRO, id)

        fun modifier(name: String) = KeyAction(KeyActionType.MODIFIER, name.lowercase())
    }
}
