package com.alphabitlabs.termboard.domain

import com.alphabitlabs.termboard.domain.model.KeyDefinition
import com.alphabitlabs.termboard.domain.model.MacroRecorder
import com.alphabitlabs.termboard.domain.model.MacroStep
import com.alphabitlabs.termboard.domain.model.MacroStepKind
import com.alphabitlabs.termboard.layout.KeyCode
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MacroRecorderTest {

    @Test
    fun `letters are recorded as text`() {
        val step = MacroRecorder.stepFor(KeyDefinition(label = "a", code = 'a'.code))
        assertThat(step?.kind).isEqualTo(MacroStepKind.TEXT)
        assertThat(step?.value).isEqualTo("a")
    }

    @Test
    fun `arrow keys are recorded as key steps`() {
        val step = MacroRecorder.stepFor(KeyDefinition(label = "", code = KeyCode.ARROW_LEFT))
        assertThat(step?.kind).isEqualTo(MacroStepKind.KEY)
        assertThat(step?.value).isEqualTo(KeyCode.ARROW_LEFT.toString())
    }

    @Test
    fun `tab enter and backspace are recorded`() {
        listOf(KeyCode.TAB, KeyCode.ENTER, KeyCode.DELETE, KeyCode.PASTE).forEach { code ->
            assertThat(MacroRecorder.stepFor(KeyDefinition(code = code))?.value).isEqualTo(code.toString())
        }
    }

    @Test
    fun `clipboard output text is recorded verbatim`() {
        val step = MacroRecorder.stepFor(KeyDefinition(label = "pinned", outputText = "pinned text"))
        assertThat(step?.kind).isEqualTo(MacroStepKind.TEXT)
        assertThat(step?.value).isEqualTo("pinned text")
    }

    @Test
    fun `modifiers and layer switches are not recorded`() {
        assertThat(MacroRecorder.stepFor(KeyDefinition(code = KeyCode.SHIFT))).isNull()
        assertThat(MacroRecorder.stepFor(KeyDefinition(code = KeyCode.CTRL))).isNull()
        assertThat(MacroRecorder.stepFor(KeyDefinition(code = KeyCode.SYM))).isNull()
        assertThat(MacroRecorder.stepFor(KeyDefinition(code = KeyCode.EMOJI))).isNull()
        assertThat(MacroRecorder.stepFor(KeyDefinition(code = KeyCode.ALPHA))).isNull()
    }

    @Test
    fun `delays are measured between presses and clamped`() {
        val recorder = MacroRecorder()
        recorder.record(KeyDefinition(code = 'a'.code), now = 1_000)
        recorder.record(KeyDefinition(code = 'b'.code), now = 1_150)
        recorder.record(KeyDefinition(code = KeyCode.ARROW_UP), now = 9_000)
        val steps = recorder.steps()
        assertThat(steps[0].delayMs).isEqualTo(0)
        assertThat(steps[1].delayMs).isEqualTo(150)
        assertThat(steps[2].delayMs).isEqualTo(MacroStep.MAX_DELAY_MS)
    }

    @Test
    fun `reset clears the recording`() {
        val recorder = MacroRecorder()
        recorder.record(KeyDefinition(code = 'a'.code), now = 1)
        assertThat(recorder.steps()).hasSize(1)
        recorder.reset()
        assertThat(recorder.steps()).isEmpty()
    }

    @Test
    fun `describe counts steps`() {
        assertThat(MacroRecorder.describe(emptyList())).isEqualTo("No steps")
        assertThat(
            MacroRecorder.describe(listOf(MacroStep(MacroStepKind.TEXT, "a"))),
        ).isEqualTo("1 step")
        assertThat(
            MacroRecorder.describe(
                listOf(MacroStep(MacroStepKind.TEXT, "a"), MacroStep(MacroStepKind.KEY, "9")),
            ),
        ).isEqualTo("2 steps")
    }
}
