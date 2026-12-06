package com.alphabitlabs.termboard.data.codec

import com.alphabitlabs.termboard.domain.model.CustomKey
import com.alphabitlabs.termboard.domain.model.CustomLayout
import com.alphabitlabs.termboard.domain.model.KeyAction
import com.alphabitlabs.termboard.domain.model.KeyActionType
import com.alphabitlabs.termboard.domain.model.Macro
import com.alphabitlabs.termboard.domain.model.MacroStep
import com.alphabitlabs.termboard.domain.model.MacroStepKind

/**
 * Text encoding for the user's custom layouts and macros.
 *
 * DataStore only holds primitives, and pulling in a JSON library for two small
 * collections is not worth it. The four ASCII control characters below cannot be
 * typed into a key caption or a macro name, which keeps the format unambiguous,
 * and decoding is defensive: a corrupt entry is skipped instead of crashing the
 * keyboard (which would leave the user with no input method at all).
 */
private const val LAYOUT_SEP = '\u001C'
private const val ROW_SEP = '\u001D'
private const val KEY_SEP = '\u001E'
private const val FIELD_SEP = '\u001F'

/**
 * Removes the separator characters from user-provided captions/names. Values
 * (typed text, macro steps) are never touched — only the structural fields.
 */
private fun sanitize(text: String): String =
    text.filterNot { it == LAYOUT_SEP || it == ROW_SEP || it == KEY_SEP || it == FIELD_SEP }

object CustomLayoutCodec {

    /** Layouts → text. Empty list produces an empty string. */
    fun encode(layouts: List<CustomLayout>): String =
        layouts.filter { it.id.isNotBlank() }
            .joinToString(LAYOUT_SEP.toString()) { encodeLayout(it) }

    fun decode(raw: String?): List<CustomLayout> {
        if (raw.isNullOrEmpty()) return emptyList()
        return raw.split(LAYOUT_SEP).mapNotNull { decodeLayout(it) }
    }

    private fun encodeLayout(layout: CustomLayout): String {
        val head = listOf(sanitize(layout.id), sanitize(layout.name)).joinToString(FIELD_SEP.toString())
        val rows = layout.rows.joinToString(ROW_SEP.toString()) { row ->
            row.joinToString(KEY_SEP.toString()) { encodeKey(it) }
        }
        return if (rows.isEmpty()) head else head + ROW_SEP + rows
    }

    private fun decodeLayout(raw: String): CustomLayout? {
        if (raw.isEmpty()) return null
        val parts = raw.split(ROW_SEP)
        val head = parts[0].split(FIELD_SEP)
        val id = head.getOrNull(0).orEmpty()
        if (id.isBlank()) return null
        val name = head.getOrNull(1).orEmpty().ifBlank { "Layout" }
        val rows = parts.drop(1).mapNotNull { row ->
            row.split(KEY_SEP).mapNotNull { decodeKey(it) }.takeIf { it.isNotEmpty() }
        }
        return CustomLayout(id = id, name = name, rows = rows)
    }

    private fun encodeKey(key: CustomKey): String = listOf(
        sanitize(key.label),
        key.weight.toString(),
        key.action.type.id,
        key.action.value,
        key.longPressAction.type.id,
        key.longPressAction.value,
    ).joinToString(FIELD_SEP.toString())

    private fun decodeKey(raw: String): CustomKey? {
        if (raw.isEmpty()) return null
        val f = raw.split(FIELD_SEP)
        val weight = f.getOrNull(1)?.toFloatOrNull() ?: 1f
        return CustomKey(
            label = f.getOrNull(0).orEmpty(),
            weight = weight.coerceIn(CustomLayout.MIN_WEIGHT, CustomLayout.MAX_WEIGHT),
            action = decodeAction(f.getOrNull(2), f.getOrNull(3)),
            longPressAction = decodeAction(f.getOrNull(4), f.getOrNull(5)),
        )
    }

    private fun decodeAction(type: String?, value: String?): KeyAction {
        val parsed = KeyActionType.fromId(type.orEmpty())
        return if (parsed == KeyActionType.NONE) KeyAction.None else KeyAction(parsed, value.orEmpty())
    }
}

object MacroCodec {

    fun encode(macros: List<Macro>): String =
        macros.filter { it.id.isNotBlank() }
            .joinToString(LAYOUT_SEP.toString()) { encodeMacro(it) }

    fun decode(raw: String?): List<Macro> {
        if (raw.isNullOrEmpty()) return emptyList()
        return raw.split(LAYOUT_SEP).mapNotNull { decodeMacro(it) }
    }

    private fun encodeMacro(macro: Macro): String {
        val head = listOf(sanitize(macro.id), sanitize(macro.name)).joinToString(FIELD_SEP.toString())
        val steps = macro.steps.joinToString(ROW_SEP.toString()) { step ->
            listOf(step.kind.id, step.value, step.delayMs.toString()).joinToString(FIELD_SEP.toString())
        }
        return if (steps.isEmpty()) head else head + ROW_SEP + steps
    }

    private fun decodeMacro(raw: String): Macro? {
        if (raw.isEmpty()) return null
        val parts = raw.split(ROW_SEP)
        val head = parts[0].split(FIELD_SEP)
        val id = head.getOrNull(0).orEmpty()
        if (id.isBlank()) return null
        val name = head.getOrNull(1).orEmpty().ifBlank { "Macro" }
        val steps = parts.drop(1).map { step ->
            val f = step.split(FIELD_SEP)
            MacroStep(
                kind = MacroStepKind.fromId(f.getOrNull(0).orEmpty()),
                value = f.getOrNull(1).orEmpty(),
                delayMs = (f.getOrNull(2)?.toIntOrNull() ?: 0)
                    .coerceIn(0, MacroStep.MAX_DELAY_MS),
            )
        }
        return Macro(id = id, name = name, steps = steps)
    }
}
