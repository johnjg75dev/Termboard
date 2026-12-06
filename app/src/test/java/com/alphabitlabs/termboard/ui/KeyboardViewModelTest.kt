package com.alphabitlabs.termboard.ui

import app.cash.turbine.test
import com.alphabitlabs.termboard.data.db.SnippetDao
import com.alphabitlabs.termboard.data.preferences.KeyboardPreferences
import com.alphabitlabs.termboard.data.repository.SettingsRepository
import com.alphabitlabs.termboard.data.repository.SnippetRepository
import com.alphabitlabs.termboard.data.codec.CustomLayoutCodec
import com.alphabitlabs.termboard.data.codec.MacroCodec
import com.alphabitlabs.termboard.domain.model.CustomKey
import com.alphabitlabs.termboard.domain.model.CustomLayout
import com.alphabitlabs.termboard.domain.model.KeyAction
import com.alphabitlabs.termboard.domain.model.KeyActionType
import com.alphabitlabs.termboard.domain.model.KeyDefinition
import com.alphabitlabs.termboard.domain.model.KeyboardLayer
import com.alphabitlabs.termboard.domain.model.KeyboardLayoutType
import com.alphabitlabs.termboard.domain.model.Macro
import com.alphabitlabs.termboard.domain.model.MacroStep
import com.alphabitlabs.termboard.domain.model.MacroStepKind
import com.alphabitlabs.termboard.layout.KeyCode
import com.alphabitlabs.termboard.ui.keyboard.KeyboardEvent
import com.alphabitlabs.termboard.ui.keyboard.KeyboardViewModel
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class KeyboardViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var prefs: KeyboardPreferences
    private lateinit var settings: SettingsRepository
    private lateinit var snippets: SnippetRepository
    private lateinit var viewModel: KeyboardViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)

        // The DataStore is the only thing mocked; the repositories are real,
        // which keeps this test honest about the settings pipeline.
        prefs = mockk(relaxed = true)
        every { prefs.layout } returns flowOf(KeyboardLayoutType.QWERTY)
        every { prefs.themeId } returns flowOf("material_dark")
        every { prefs.customBg } returns flowOf(0xFF000000L)
        every { prefs.customFg } returns flowOf(0xFFFFFFFFL)
        every { prefs.sound } returns flowOf(false)
        every { prefs.vibrate } returns flowOf(true)
        every { prefs.vibrateMs } returns flowOf(1)
        every { prefs.preview } returns flowOf(false)
        every { prefs.borders } returns flowOf(true)
        every { prefs.topRowActions } returns flowOf(false)
        every { prefs.autoPairBrackets } returns flowOf(true)
        every { prefs.oneHanded } returns flowOf(false)
        every { prefs.sizePortrait } returns flowOf(40)
        every { prefs.sizeLandscape } returns flowOf(70)
        every { prefs.fontSize } returns flowOf(18f)
        every { prefs.symbolsMain } returns flowOf("`1234567890-=")
        every { prefs.symbolsMain2 } returns flowOf("")
        every { prefs.symbolsMainBottom } returns flowOf("\\?,")
        every { prefs.symbolsSym } returns flowOf("~!@")
        every { prefs.symbolsSym2 } returns flowOf("\\|/")
        every { prefs.symbolsSym3 } returns flowOf("")
        every { prefs.symbolsSym4 } returns flowOf("")
        every { prefs.recentEmoji } returns flowOf("")
        every { prefs.keyboardOpacity } returns flowOf(1f)
        every { prefs.keyboardFont } returns flowOf("monospace")
        every { prefs.customLayouts } returns flowOf("")
        every { prefs.macros } returns flowOf("")
        every { prefs.activeCustomLayout } returns flowOf("")
        every { prefs.agentEnabled } returns flowOf(false)

        settings = SettingsRepository(prefs)

        val dao = mockk<SnippetDao>(relaxed = true)
        every { dao.observeAll() } returns flowOf(emptyList())
        coEvery { dao.getAll() } returns emptyList()
        snippets = SnippetRepository(dao)

        viewModel = KeyboardViewModel(settings, snippets)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `starts on the normal layer with rows built`() = runTest(dispatcher) {
        val state = viewModel.state.value
        assertThat(state.layer).isEqualTo(KeyboardLayer.NORMAL)
        assertThat(state.rows).isNotEmpty()
    }

    @Test
    fun `sym key toggles to the symbol layer and back`() = runTest(dispatcher) {
        val sym = KeyDefinition(label = "SYM", code = KeyCode.SYM)
        viewModel.onKey(sym)
        assertThat(viewModel.state.value.layer).isEqualTo(KeyboardLayer.SYMBOL)
        viewModel.onKey(sym)
        assertThat(viewModel.state.value.layer).isEqualTo(KeyboardLayer.NORMAL)
    }

    @Test
    fun `ctrl plus sym opens the clipboard layer`() = runTest(dispatcher) {
        viewModel.onKey(KeyDefinition(label = "Ctrl", code = KeyCode.CTRL))
        viewModel.onKey(KeyDefinition(label = "SYM", code = KeyCode.SYM))
        assertThat(viewModel.state.value.layer).isEqualTo(KeyboardLayer.CLIPBOARD)
    }

    @Test
    fun `shift latches then clears modifiers`() = runTest(dispatcher) {
        val shift = KeyDefinition(label = "Shft", code = KeyCode.SHIFT)
        viewModel.onKey(shift)
        assertThat(viewModel.state.value.modifiers.shift).isTrue()
        viewModel.onKey(KeyDefinition(label = "a", code = 'a'.code))
        assertThat(viewModel.state.value.modifiers.shift).isFalse()
    }

    @Test
    fun `long press shift locks it`() = runTest(dispatcher) {
        val shift = KeyDefinition(label = "Shft", code = KeyCode.SHIFT)
        viewModel.onKeyLongPress(shift)
        assertThat(viewModel.state.value.modifiers.shiftLock).isTrue()
        viewModel.onKeyLongPress(shift)
        assertThat(viewModel.state.value.modifiers.shiftLock).isFalse()
    }

    @Test
    fun `long press sym opens the numeric layer`() = runTest(dispatcher) {
        viewModel.onKeyLongPress(KeyDefinition(label = "SYM", code = KeyCode.SYM))
        assertThat(viewModel.state.value.layer).isEqualTo(KeyboardLayer.NUMERIC)
    }

    @Test
    fun `number field switches to the numeric layer`() = runTest(dispatcher) {
        viewModel.onEditorInputType(android.text.InputType.TYPE_CLASS_NUMBER)
        assertThat(viewModel.state.value.layer).isEqualTo(KeyboardLayer.NUMERIC)
        viewModel.onEditorInputType(android.text.InputType.TYPE_CLASS_TEXT)
        assertThat(viewModel.state.value.layer).isEqualTo(KeyboardLayer.NORMAL)
    }

    @Test
    fun `printable key emits a key event`() = runTest(dispatcher) {
        viewModel.events.test {
            viewModel.onKey(KeyDefinition(label = "a", code = 'a'.code))
            val event = awaitItem()
            assertThat(event).isInstanceOf(KeyboardEvent.KeyPressed::class.java)
        }
    }

    @Test
    fun `escape long press asks the IME to hide`() = runTest(dispatcher) {
        viewModel.events.test {
            viewModel.onKeyLongPress(KeyDefinition(label = "Esc", code = KeyCode.ESCAPE))
            assertThat(awaitItem()).isEqualTo(KeyboardEvent.HideKeyboard)
        }
    }

    @Test
    fun `emoji key opens the emoji layer with rows built`() = runTest(dispatcher) {
        viewModel.onKey(KeyDefinition(label = "\u263A", code = KeyCode.EMOJI))
        assertThat(viewModel.state.value.layer).isEqualTo(KeyboardLayer.EMOJI)
        assertThat(viewModel.state.value.rows.flatten().mapNotNull { it.outputText }).isNotEmpty()
    }

    @Test
    fun `emoji keys commit text instead of key events`() = runTest(dispatcher) {
        viewModel.showLayer(KeyboardLayer.EMOJI)
        viewModel.events.test {
            viewModel.onKey(KeyDefinition(label = "\uD83D\uDE00", outputText = "\uD83D\uDE00"))
            assertThat(awaitItem()).isEqualTo(KeyboardEvent.CommitText("\uD83D\uDE00"))
        }
    }

    @Test
    fun `alpha key returns from the emoji layer to the letters`() = runTest(dispatcher) {
        viewModel.showLayer(KeyboardLayer.EMOJI)
        viewModel.onKey(KeyDefinition(label = "ABC", code = KeyCode.ALPHA))
        assertThat(viewModel.state.value.layer).isEqualTo(KeyboardLayer.NORMAL)
    }

    @Test
    fun `long press on the emoji key opens the clipboard layer`() = runTest(dispatcher) {
        viewModel.onKeyLongPress(KeyDefinition(label = "\u263A", code = KeyCode.EMOJI))
        assertThat(viewModel.state.value.layer).isEqualTo(KeyboardLayer.CLIPBOARD)
    }

    @Test
    fun `new input session clears latched modifiers`() = runTest(dispatcher) {
        viewModel.onKey(KeyDefinition(label = "Ctrl", code = KeyCode.CTRL))
        assertThat(viewModel.state.value.modifiers.ctrl).isTrue()
        viewModel.resetTransientState()
        assertThat(viewModel.state.value.modifiers.ctrl).isFalse()
    }


    /** Builds a view model whose settings resolve the given stored values. */
    private fun viewModelWith(customLayouts: String, active: String = "", macros: String = ""): KeyboardViewModel {
        every { prefs.customLayouts } returns flowOf(customLayouts)
        every { prefs.activeCustomLayout } returns flowOf(active)
        every { prefs.macros } returns flowOf(macros)
        return KeyboardViewModel(SettingsRepository(prefs), snippets)
    }

    private fun trackpad(text: String) = CustomLayout(
        id = "layout_test",
        name = "Test",
        rows = listOf(
            listOf(CustomKey.text("A", text), CustomKey.key("←", KeyCode.ARROW_LEFT)),
        ),
    )

    @Test
    fun `active custom layout replaces the letter rows`() = runTest(dispatcher) {
        val layout = trackpad("hi")
        val vm = viewModelWith(
            customLayouts = CustomLayoutCodec.encode(listOf(layout)),
            active = layout.id,
        )
        assertThat(vm.state.value.customLayout?.id).isEqualTo(layout.id)
        assertThat(vm.state.value.rows).hasSize(1)
        assertThat(vm.state.value.rows[0][0].label).isEqualTo("A")
    }

    @Test
    fun `custom text key commits its text`() = runTest(dispatcher) {
        val layout = trackpad("hi")
        val vm = viewModelWith(
            customLayouts = CustomLayoutCodec.encode(listOf(layout)),
            active = layout.id,
        )
        vm.events.test {
            vm.onKey(vm.state.value.rows[0][0])
            assertThat(awaitItem()).isEqualTo(KeyboardEvent.CommitText("hi"))
        }
    }

    @Test
    fun `custom long-press action runs instead of the tap action`() = runTest(dispatcher) {
        val key = CustomKey(
            label = "A",
            action = KeyAction.text("tap"),
            longPressAction = KeyAction.key(KeyCode.ARROW_UP),
        )
        val layout = CustomLayout("layout_lp", "LP", listOf(listOf(key)))
        val vm = viewModelWith(
            customLayouts = CustomLayoutCodec.encode(listOf(layout)),
            active = layout.id,
        )
        vm.events.test {
            vm.onKeyLongPress(vm.state.value.rows[0][0])
            val event = awaitItem()
            assertThat(event).isInstanceOf(KeyboardEvent.KeyPressed::class.java)
            assertThat((event as KeyboardEvent.KeyPressed).key.code).isEqualTo(KeyCode.ARROW_UP)
        }
    }

    @Test
    fun `an unassigned custom key sends nothing`() = runTest(dispatcher) {
        val layout = CustomLayout("layout_empty", "Empty", listOf(listOf(CustomKey(label = "?"))))
        val vm = viewModelWith(
            customLayouts = CustomLayoutCodec.encode(listOf(layout)),
            active = layout.id,
        )
        vm.events.test {
            vm.onKey(vm.state.value.rows[0][0])
            expectNoEvents()
        }
    }

    @Test
    fun `numeric fields fall back to the numeric pad`() = runTest(dispatcher) {
        val layout = trackpad("hi")
        val vm = viewModelWith(
            customLayouts = CustomLayoutCodec.encode(listOf(layout)),
            active = layout.id,
        )
        vm.onEditorInputType(android.text.InputType.TYPE_CLASS_NUMBER)
        assertThat(vm.state.value.layer).isEqualTo(KeyboardLayer.NUMERIC)
        vm.onEditorInputType(android.text.InputType.TYPE_CLASS_TEXT)
        assertThat(vm.state.value.rows[0][0].label).isEqualTo("A")
    }

    @Test
    fun `swiping cycles through the built-in layouts`() = runTest(dispatcher) {
        viewModel.cycleLayout(1)
        assertThat(viewModel.state.value.layoutType).isEqualTo(KeyboardLayoutType.entries[1])
        assertThat(viewModel.state.value.layoutType).isNotEqualTo(KeyboardLayoutType.QWERTY)
        viewModel.cycleLayout(-1)
        assertThat(viewModel.state.value.layoutType).isEqualTo(KeyboardLayoutType.QWERTY)
        // ...and one step backwards wraps around to the last built-in layout.
        viewModel.cycleLayout(-1)
        assertThat(viewModel.state.value.layoutType).isEqualTo(KeyboardLayoutType.entries.last())
    }

    @Test
    fun `swiping past the built-in layouts reaches custom ones`() = runTest(dispatcher) {
        val layout = trackpad("hi")
        val vm = viewModelWith(
            customLayouts = CustomLayoutCodec.encode(listOf(layout)),
        )
        repeat(KeyboardLayoutType.entries.size) { vm.cycleLayout(1) }
        assertThat(vm.state.value.customLayout?.id).isEqualTo(layout.id)
        vm.cycleLayout(1)
        assertThat(vm.state.value.customLayout).isNull()
        assertThat(vm.state.value.layoutType).isEqualTo(KeyboardLayoutType.QWERTY)
    }

    @Test
    fun `macro replays text and cursor steps in order`() = runTest(dispatcher) {
        val macro = Macro(
            id = "macro_1",
            name = "Move",
            steps = listOf(
                MacroStep(MacroStepKind.TEXT, "ab"),
                MacroStep(MacroStepKind.KEY, KeyCode.ARROW_LEFT.toString()),
                MacroStep(MacroStepKind.KEY, KeyCode.ENTER.toString()),
            ),
        )
        val vm = viewModelWith(customLayouts = "", macros = MacroCodec.encode(listOf(macro)))
        vm.events.test {
            vm.playMacro(macro)
            assertThat(awaitItem()).isEqualTo(KeyboardEvent.CommitText("ab"))
            assertThat((awaitItem() as KeyboardEvent.KeyPressed).key.code).isEqualTo(KeyCode.ARROW_LEFT)
            assertThat((awaitItem() as KeyboardEvent.KeyPressed).key.code).isEqualTo(KeyCode.ENTER)
        }
    }

    @Test
    fun `keyboard font and opacity come from settings`() = runTest(dispatcher) {
        every { prefs.keyboardOpacity } returns flowOf(0.6f)
        every { prefs.keyboardFont } returns flowOf("serif")
        val vm = KeyboardViewModel(SettingsRepository(prefs), snippets)
        assertThat(vm.state.value.opacity).isEqualTo(0.6f)
        assertThat(vm.state.value.font).isEqualTo(com.alphabitlabs.termboard.domain.model.KeyboardFont.SERIF)
    }

    @Test
    fun `clipboard layer reads the clipboard once`() = runTest(dispatcher) {
        var reads = 0
        viewModel.clipboardReader = { reads++; "copied!" }
        viewModel.onKey(KeyDefinition(label = "Ctrl", code = KeyCode.CTRL))
        viewModel.onKey(KeyDefinition(label = "SYM", code = KeyCode.SYM))
        assertThat(reads).isEqualTo(1)
        assertThat(viewModel.state.value.clipboardText).isEqualTo("copied!")
    }
}
