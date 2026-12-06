package com.alphabitlabs.termboard.domain.model

import com.alphabitlabs.termboard.layout.KeyCode
import java.util.UUID

/**
 * One key of a user-built layout.
 *
 * [weight] is the key's relative width inside its row (1f = a normal key), which
 * is how "individual button sizing" is stored. [action] runs on tap and
 * [longPressAction] on long-press, so a single key can do two different things.
 */
data class CustomKey(
    val label: String = "",
    val weight: Float = 1f,
    val action: KeyAction = KeyAction.None,
    val longPressAction: KeyAction = KeyAction.None,
) {
    /** Caption shown when the user has not typed one. */
    fun caption(): String = label.ifBlank { action.type.label }

    companion object {
        fun text(label: String, value: String = label, weight: Float = 1f) =
            CustomKey(label, weight, KeyAction.text(value))

        fun key(label: String, code: Int, weight: Float = 1f) =
            CustomKey(label, weight, KeyAction.key(code))

        val Trackpad = CustomKey("", 1.4f, KeyAction(KeyActionType.TOUCHPAD))
    }
}

/**
 * A whole-keyboard layout defined by the user: rows of [CustomKey]s, each with its
 * own caption, width and press/long-press action. Swiping on the keyboard cycles
 * through the built-in layouts and these.
 */
data class CustomLayout(
    val id: String,
    val name: String,
    val rows: List<List<CustomKey>> = emptyList(),
) {
    val keyCount: Int get() = rows.sumOf { it.size }

    fun withRows(rows: List<List<CustomKey>>): CustomLayout {
        val cleaned = rows.map { it.toList() }.filter { it.isNotEmpty() }
        return copy(rows = cleaned)
    }

    companion object {
        const val MIN_WEIGHT = 0.4f
        const val MAX_WEIGHT = 6f

        fun newId(): String = "layout_" + UUID.randomUUID().toString().replace("-", "").take(10)

        /** A starter layout: a few useful terminal keys plus a trackpad. */
        fun create(name: String): CustomLayout = CustomLayout(
            id = newId(),
            name = name,
            rows = listOf(
                listOf(
                    CustomKey.key("Esc", KeyCode.ESCAPE),
                    CustomKey.key("Tab", KeyCode.TAB),
                    CustomKey.key("⏎", KeyCode.ENTER, weight = 1.2f),
                ),
                listOf(
                    CustomKey.key("Ctrl", KeyCode.CTRL, weight = 1.2f).copy(
                        action = KeyAction.modifier("ctrl"),
                    ),
                    CustomKey.Trackpad,
                    CustomKey.key("⌫", KeyCode.DELETE, weight = 1.2f),
                ),
                listOf(
                    CustomKey.key("←", KeyCode.ARROW_LEFT),
                    CustomKey.key("↑", KeyCode.ARROW_UP),
                    CustomKey.key("↓", KeyCode.ARROW_DOWN),
                    CustomKey.key("→", KeyCode.ARROW_RIGHT),
                ),
            ),
        )
    }
}
