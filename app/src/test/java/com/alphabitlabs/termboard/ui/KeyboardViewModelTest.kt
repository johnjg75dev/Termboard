package com.alphabitlabs.termboard.ui

import app.cash.turbine.test
import com.alphabitlabs.termboard.data.db.SnippetDao
import com.alphabitlabs.termboard.data.preferences.KeyboardPreferences
import com.alphabitlabs.termboard.data.repository.SettingsRepository
import com.alphabitlabs.termboard.data.repository.SnippetRepository
import com.alphabitlabs.termboard.domain.model.KeyDefinition
import com.alphabitlabs.termboard.domain.model.KeyboardLayer
import com.alphabitlabs.termboard.domain.model.KeyboardLayoutType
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
