package com.alphabitlabs.termboard.layout

import com.alphabitlabs.termboard.domain.model.KeyDefinition
import com.alphabitlabs.termboard.domain.model.KeyIcon

/**
 * Kotlin DSL builder for keyboard rows. Replaces the Java
 * KeyboardLayoutBuilder / KeyboardLayoutRowBuilder / Box trio.
 *
 * Example:
 * ```
 * LayoutBuilder().apply {
 *   row { key('q'); key('w') }
 *   row { shiftKey(); key('z'); backspaceKey() }
 * }.build()
 * ```
 */
class LayoutBuilder {
    private val rows = mutableListOf<MutableList<KeyDefinition>>()
    private var currentRow: MutableList<KeyDefinition>? = null

    fun row(block: LayoutBuilder.() -> Unit): LayoutBuilder {
        currentRow = mutableListOf()
        rows += currentRow!!
        block()
        currentRow = null
        return this
    }

    private fun ensureRow(): MutableList<KeyDefinition> {
        if (currentRow == null) {
            currentRow = mutableListOf()
            rows += currentRow!!
        }
        return currentRow!!
    }

    fun key(
        label: String,
        code: Int = 0,
        weight: Float = 1f,
        icon: KeyIcon? = null,
        isRepeatable: Boolean = false,
        isModifier: Boolean = false,
        outputText: String? = null,
        onShiftLabel: String? = null,
        onCtrlLabel: String? = null,
        longPressOptions: List<String> = emptyList(),
    ): LayoutBuilder {
        ensureRow() += KeyDefinition(
            label = label, code = code, weight = weight, icon = icon,
            isRepeatable = isRepeatable, isModifier = isModifier,
            outputText = outputText, onShiftLabel = onShiftLabel,
            onCtrlLabel = onCtrlLabel, longPressOptions = longPressOptions,
        )
        return this
    }

    fun key(char: Char, weight: Float = 1f): LayoutBuilder =
        key(char.toString(), char.code, weight = weight,
            onShiftLabel = char.uppercase(),
            longPressOptions = LongPressMap.forChar(char))

    fun shiftKey(): LayoutBuilder = key(
        "Shft", KeyCode.SHIFT, weight = 1.5f, isModifier = true, onShiftLabel = "SHFT")

    fun ctrlKey(): LayoutBuilder = key(
        "Ctrl", KeyCode.CTRL, weight = 1.5f, isModifier = true, onCtrlLabel = "CTRL")

    fun backspaceKey(): LayoutBuilder = key(
        "", KeyCode.DELETE, icon = KeyIcon.BACKSPACE, isRepeatable = true)

    fun enterKey(): LayoutBuilder = key(
        "", KeyCode.ENTER, weight = 1.5f, icon = KeyIcon.ENTER)

    fun spaceKey(weight: Float = 2f): LayoutBuilder = key(
        "", KeyCode.SPACE, weight = weight, icon = KeyIcon.SPACE)

    fun tabKey(): LayoutBuilder = key("Tab", KeyCode.TAB)

    fun escKey(): LayoutBuilder = key("Esc", KeyCode.ESCAPE)

    fun symKey(): LayoutBuilder = key(
        "SYM", KeyCode.SYM, weight = 1.3f, onCtrlLabel = "CLIP")

    /** Smiley key: tap for emoji, long-press for the clipboard / snippets layer. */
    fun emojiKey(): LayoutBuilder = key(
        "\u263A", KeyCode.EMOJI, weight = 1f)

    fun build(): List<List<KeyDefinition>> = rows.filter { it.isNotEmpty() }
}

/** Long-press alternatives — NEW feature (old app had none). */
object LongPressMap {
    private val map: Map<Char, List<String>> = mapOf(
        'a' to listOf("à", "á", "â", "ä", "ã", "å", "æ", "A"),
        'e' to listOf("è", "é", "ê", "ë", "E"),
        'i' to listOf("ì", "í", "î", "ï", "I"),
        'o' to listOf("ò", "ó", "ô", "ö", "õ", "ø", "O"),
        'u' to listOf("ù", "ú", "û", "ü", "U"),
        'n' to listOf("ñ", "N"),
        'c' to listOf("ç", "C"),
        's' to listOf("ß", "S"),
        'y' to listOf("ÿ", "Y"),
        '0' to listOf("°", "º"),
        '1' to listOf("¹", "¡"),
        '2' to listOf("²", "¿"),
        '3' to listOf("³", "€", "£"),
        '4' to listOf("$", "¢"),
        '5' to listOf("%", "‰"),
        '6' to listOf("^", "¦"),
        '7' to listOf("&", "§"),
        '8' to listOf("*", "•"),
        '9' to listOf("(", ")"),
        '.' to listOf(",", "…", "·"),
        ',' to listOf(";", ":", "·"),
        '/' to listOf("\\", "|"),
        '-' to listOf("–", "—", "_"),
        ' ' to listOf("\n", "\t"),
    )

    fun forChar(c: Char): List<String> = map[c.lowercaseChar()] ?: emptyList()
}
