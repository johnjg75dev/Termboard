package com.alphabitlabs.termboard.data

import com.alphabitlabs.termboard.data.codec.CustomLayoutCodec
import com.alphabitlabs.termboard.data.codec.MacroCodec
import com.alphabitlabs.termboard.domain.model.CustomKey
import com.alphabitlabs.termboard.domain.model.CustomLayout
import com.alphabitlabs.termboard.domain.model.KeyAction
import com.alphabitlabs.termboard.domain.model.KeyActionType
import com.alphabitlabs.termboard.domain.model.Macro
import com.alphabitlabs.termboard.domain.model.MacroStep
import com.alphabitlabs.termboard.domain.model.MacroStepKind
import com.alphabitlabs.termboard.layout.KeyCode
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class KeyboardCodecTest {

    private val layout = CustomLayout(
        id = "layout_a",
        name = "Terminal",
        rows = listOf(
            listOf(
                CustomKey("Esc", 1f, KeyAction.key(KeyCode.ESCAPE)),
                CustomKey("Tab", 1.5f, KeyAction.key(KeyCode.TAB), KeyAction.text("  ")),
                CustomKey.Trackpad,
            ),
            listOf(
                CustomKey("Copy", 2f, KeyAction.key(KeyCode.COPY)),
                CustomKey("Mac", 1f, KeyAction.macro("macro_1"), KeyAction(KeyActionType.NEXT_LAYOUT)),
            ),
        ),
    )

    @Test
    fun `layouts survive a round trip`() {
        val decoded = CustomLayoutCodec.decode(CustomLayoutCodec.encode(listOf(layout)))
        assertThat(decoded).isEqualTo(listOf(layout))
    }

    @Test
    fun `trackpad and long-press actions survive`() {
        val decoded = CustomLayoutCodec.decode(CustomLayoutCodec.encode(listOf(layout))).single()
        assertThat(decoded.rows[0][2].action.type).isEqualTo(KeyActionType.TOUCHPAD)
        assertThat(decoded.rows[1][1].longPressAction.type).isEqualTo(KeyActionType.NEXT_LAYOUT)
    }

    @Test
    fun `key width survives`() {
        val decoded = CustomLayoutCodec.decode(CustomLayoutCodec.encode(listOf(layout))).single()
        assertThat(decoded.rows[1][0].weight).isEqualTo(2f)
    }

    @Test
    fun `empty and null input decode to no layouts`() {
        assertThat(CustomLayoutCodec.decode("")).isEmpty()
        assertThat(CustomLayoutCodec.decode(null)).isEmpty()
    }

    @Test
    fun `corrupt entries are skipped instead of crashing`() {
        val raw = CustomLayoutCodec.encode(listOf(layout))
        assertThat(CustomLayoutCodec.decode("\u001C$raw\u001C")).hasSize(1)
    }

    @Test
    fun `separator characters are stripped from captions`() {
        val dirty = CustomLayout("d", "Na\u001Cme", listOf(listOf(CustomKey("x\u001Fy", 1f, KeyAction.text("t")))))
        val decoded = CustomLayoutCodec.decode(CustomLayoutCodec.encode(listOf(dirty))).single()
        assertThat(decoded.name).isEqualTo("Name")
        assertThat(decoded.rows[0][0].label).isEqualTo("xy")
        assertThat(decoded.rows[0][0].action.value).isEqualTo("t")
    }

    @Test
    fun `macros survive a round trip`() {
        val macro = Macro(
            id = "macro_1",
            name = "Login",
            steps = listOf(
                MacroStep(MacroStepKind.TEXT, "user"),
                MacroStep(MacroStepKind.KEY, KeyCode.TAB.toString(), 120),
                MacroStep(MacroStepKind.KEY, KeyCode.ARROW_LEFT.toString(), 5),
                MacroStep(MacroStepKind.PAUSE, "", 300),
            ),
        )
        val decoded = MacroCodec.decode(MacroCodec.encode(listOf(macro)))
        assertThat(decoded).isEqualTo(listOf(macro))
    }

    @Test
    fun `macro delays are clamped on decode`() {
        val huge = Macro("m", "M", listOf(MacroStep(MacroStepKind.TEXT, "a", 999_999)))
        val decoded = MacroCodec.decode(MacroCodec.encode(listOf(huge))).single()
        assertThat(decoded.steps.single().delayMs).isEqualTo(MacroStep.MAX_DELAY_MS)
    }

    @Test
    fun `empty macro list encodes to an empty string`() {
        assertThat(MacroCodec.encode(emptyList())).isEmpty()
        assertThat(MacroCodec.decode("")).isEmpty()
    }
}
