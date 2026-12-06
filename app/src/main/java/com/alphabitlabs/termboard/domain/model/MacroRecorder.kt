package com.alphabitlabs.termboard.domain.model

import com.alphabitlabs.termboard.layout.KeyCode

/**
 * Turns key presses into macro steps.
 *
 * Recording taps *and* cursor movements is the point: letters and punctuation are
 * recorded as `TEXT` steps, while special keys (arrows, Tab, Enter, Backspace,
 * Home/End, Page Up/Down, clipboard actions) are recorded as `KEY` steps that the
 * playback path replays through the normal key-event handler, so a macro can move
 * the cursor as well as type.
 *
 * Timing is captured per step but clamped, and modifier keys are not recorded —
 * holding Shift while recording a capital letter already produces the right text.
 */
class MacroRecorder {

    private val recorded = mutableListOf<MacroStep>()
    private var lastAt: Long? = null

    fun reset() {
        recorded.clear()
        lastAt = null
    }

    /** Records [key]; [now] is injectable so the recorder stays unit-testable. */
    fun record(key: KeyDefinition, now: Long = System.currentTimeMillis()): List<MacroStep> {
        val base = stepFor(key) ?: return steps()
        val previous = lastAt
        val delay = if (previous == null) 0 else (now - previous).coerceIn(0, MacroStep.MAX_DELAY_MS.toLong()).toInt()
        lastAt = now
        recorded += base.copy(delayMs = delay)
        return steps()
    }

    fun steps(): List<MacroStep> = recorded.toList()

    companion object {
        /**
         * Maps a key to the step that reproduces it, or null for keys that should
         * not be part of a macro (modifiers, layer switches, layout cycling).
         */
        fun stepFor(key: KeyDefinition): MacroStep? {
            key.outputText?.takeIf { it.isNotEmpty() }?.let { return MacroStep(MacroStepKind.TEXT, it) }
            val code = key.code
            // Layer switches and pseudo keys are not part of a macro: replaying
            // them would change the keyboard rather than the text.
            if (code == 0 || code in IGNORED_CODES) return null
            // Printable characters (letters, digits, punctuation, space) are text.
            if (code in 0x20..0x2FF) return MacroStep(MacroStepKind.TEXT, String(Character.toChars(code)))
            // Anything else is a special key: arrows, Tab, Enter, Backspace, F-keys…
            return MacroStep(MacroStepKind.KEY, code.toString())
        }

        private val IGNORED_CODES = setOf(
            KeyCode.SHIFT,
            KeyCode.CTRL,
            KeyCode.SYM,
            KeyCode.ALPHA,
            KeyCode.EMOJI,
            KeyCode.REFRESH_CLIPBOARD,
        )

        /** Order-insensitive, human-readable summary used in the macro list. */
        fun describe(steps: List<MacroStep>): String = when {
            steps.isEmpty() -> "No steps"
            steps.size == 1 -> "1 step"
            else -> "${steps.size} steps"
        }
    }
}
