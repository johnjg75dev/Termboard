package com.alphabitlabs.termboard.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alphabitlabs.termboard.agent.AgentConfig
import com.alphabitlabs.termboard.agent.LlmRequest
import com.alphabitlabs.termboard.agent.OpenAiTransport
import com.alphabitlabs.termboard.agent.WireMessage
import com.alphabitlabs.termboard.data.repository.SettingsRepository
import com.alphabitlabs.termboard.data.repository.SnippetRepository
import com.alphabitlabs.termboard.domain.model.AgentEndpointPreset
import com.alphabitlabs.termboard.domain.model.AgentSettings
import com.alphabitlabs.termboard.domain.model.CustomKey
import com.alphabitlabs.termboard.domain.model.CustomLayout
import com.alphabitlabs.termboard.domain.model.KeyboardFont
import com.alphabitlabs.termboard.domain.model.KeyboardLayoutType
import com.alphabitlabs.termboard.domain.model.KeyboardTheme
import com.alphabitlabs.termboard.domain.model.Macro
import com.alphabitlabs.termboard.domain.model.MacroStep
import com.alphabitlabs.termboard.domain.model.Snippet
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val theme: KeyboardTheme = KeyboardTheme.MaterialDark,
    val layoutType: KeyboardLayoutType = KeyboardLayoutType.QWERTY,
    val sound: Boolean = false,
    val vibrate: Boolean = true,
    val vibrateMs: Int = 1,
    val preview: Boolean = false,
    val borders: Boolean = true,
    val topRowActions: Boolean = false,
    val notification: Boolean = false,
    val autoPairBrackets: Boolean = true,
    val oneHanded: Boolean = false,
    val floating: Boolean = false,
    val sizePortrait: Int = 40,
    val sizeLandscape: Int = 70,
    val fontSize: Float = 18f,
    val symbolsMain: String = "",
    val symbolsMain2: String = "",
    val symbolsMainBottom: String = "",
    val symbolsSym: String = "",
    val symbolsSym2: String = "",
    val symbolsSym3: String = "",
    val symbolsSym4: String = "",
    val snippets: List<Snippet> = emptyList(),
) {
    val darkTheme: Boolean get() = theme.isDark
}

/** Result of the "test connection" button. */
sealed interface AgentTestState {
    data object Idle : AgentTestState

    data object Testing : AgentTestState

    data object Ok : AgentTestState

    data class Failed(val message: String) : AgentTestState
}

/** State of the custom-layout / macro / look settings screens. */
data class StudioUiState(
    val layouts: List<CustomLayout> = emptyList(),
    val macros: List<Macro> = emptyList(),
    val activeLayoutId: String = "",
    val opacity: Float = 1f,
    val font: KeyboardFont = KeyboardFont.MONOSPACE,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val snippetRepository: SnippetRepository,
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        settings.settings,
        snippetRepository.snippets,
    ) { s, snippets ->
        SettingsUiState(
            theme = s.theme,
            layoutType = s.layoutType,
            sound = s.sound,
            vibrate = s.vibrate,
            vibrateMs = s.vibrateMs,
            preview = s.preview,
            borders = s.borders,
            topRowActions = s.topRowActions,
            notification = s.notification,
            autoPairBrackets = s.autoPairBrackets,
            oneHanded = s.oneHanded,
            floating = s.floating,
            sizePortrait = s.sizePortrait,
            sizeLandscape = s.sizeLandscape,
            fontSize = s.fontSize,
            symbolsMain = s.symbolsMain,
            symbolsMain2 = s.symbolsMain2,
            symbolsMainBottom = s.symbolsMainBottom,
            symbolsSym = s.symbolsSym,
            symbolsSym2 = s.symbolsSym2,
            symbolsSym3 = s.symbolsSym3,
            symbolsSym4 = s.symbolsSym4,
            snippets = snippets,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    val studioState: StateFlow<StudioUiState> = combine(
        settings.customLayouts,
        settings.macros,
        settings.activeCustomLayoutId,
        settings.keyboardOpacity,
        settings.keyboardFont,
    ) { layouts, macros, activeId, opacity, font ->
        StudioUiState(layouts, macros, activeId, opacity, font)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StudioUiState())

    /** In-keyboard assistant configuration. */
    val agent: StateFlow<AgentSettings> = settings.agent
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AgentSettings())

    private val _agentTest = MutableStateFlow<AgentTestState>(AgentTestState.Idle)
    val agentTest: StateFlow<AgentTestState> = _agentTest.asStateFlow()

    init {
        viewModelScope.launch { snippetRepository.seedDefaultsIfEmpty() }
    }

    fun setAgentEnabled(v: Boolean) = viewModelScope.launch { settings.setAgentEnabled(v) }
    fun setAgentBaseUrl(v: String) = viewModelScope.launch { settings.setAgentBaseUrl(v) }
    fun setAgentApiKey(v: String) = viewModelScope.launch { settings.setAgentApiKey(v) }
    fun setAgentModel(v: String) = viewModelScope.launch { settings.setAgentModel(v) }
    fun setAgentTemperature(v: Float) = viewModelScope.launch { settings.setAgentTemperature(v) }
    fun setAgentSystemPrompt(v: String) = viewModelScope.launch { settings.setAgentSystemPrompt(v) }
    fun setAgentToolsEnabled(v: Boolean) = viewModelScope.launch { settings.setAgentToolsEnabled(v) }
    fun setAgentVisionEnabled(v: Boolean) = viewModelScope.launch { settings.setAgentVisionEnabled(v) }
    fun setAgentAutoApprove(v: Boolean) = viewModelScope.launch { settings.setAgentAutoApprove(v) }

    /** Fills the endpoint fields from a preset, keeping an edited API key. */
    fun applyAgentPreset(preset: AgentEndpointPreset) = viewModelScope.launch {
        settings.setAgentPreset(preset.id)
        if (preset.baseUrl.isNotEmpty()) settings.setAgentBaseUrl(preset.baseUrl)
        if (preset.model.isNotEmpty()) settings.setAgentModel(preset.model)
        _agentTest.value = AgentTestState.Idle
    }

    /** Sends a one-line prompt to the configured endpoint and reports what happened. */
    fun testAgentConnection() = viewModelScope.launch {
        val current = agent.value
        if (!current.configured) {
            _agentTest.value = AgentTestState.Failed("Set a base URL and a model first.")
            return@launch
        }
        _agentTest.value = AgentTestState.Testing
        val request = LlmRequest(
            baseUrl = current.baseUrl,
            apiKey = current.apiKey,
            model = current.model,
            temperature = 0.0,
            messages = listOf(WireMessage.User("ping")),
        )
        _agentTest.value = try {
            OpenAiTransport().ping(request)
            AgentTestState.Ok
        } catch (error: Exception) {
            AgentTestState.Failed(error.message ?: "The endpoint did not answer")
        }
    }

    fun setThemeId(id: String) = viewModelScope.launch { settings.setThemeId(id) }
    fun setCustomColors(bg: Long, fg: Long) = viewModelScope.launch { settings.setCustomColors(bg, fg) }
    fun setLayout(type: KeyboardLayoutType) = viewModelScope.launch { settings.setLayout(type) }
    fun setSound(v: Boolean) = viewModelScope.launch { settings.setSound(v) }
    fun setVibrate(v: Boolean) = viewModelScope.launch { settings.setVibrate(v) }
    fun setVibrateMs(v: Int) = viewModelScope.launch { settings.setVibrateMs(v) }
    fun setPreview(v: Boolean) = viewModelScope.launch { settings.setPreview(v) }
    fun setBorders(v: Boolean) = viewModelScope.launch { settings.setBorders(v) }
    fun setTopRowActions(v: Boolean) = viewModelScope.launch { settings.setTopRowActions(v) }
    fun setNotification(v: Boolean) = viewModelScope.launch { settings.setNotification(v) }
    fun setAutoPairBrackets(v: Boolean) = viewModelScope.launch { settings.setAutoPairBrackets(v) }
    fun setOneHanded(v: Boolean) = viewModelScope.launch { settings.setOneHanded(v) }
    fun setFloating(v: Boolean) = viewModelScope.launch { settings.setFloating(v) }
    fun setSizePortrait(v: Int) = viewModelScope.launch { settings.setSizePortrait(v) }
    fun setSizeLandscape(v: Int) = viewModelScope.launch { settings.setSizeLandscape(v) }
    fun setFontSize(v: Float) = viewModelScope.launch { settings.setFontSize(v) }
    fun setSymbolsMain(v: String) = viewModelScope.launch { settings.setSymbolsMain(v) }
    fun setSymbolsMain2(v: String) = viewModelScope.launch { settings.setSymbolsMain2(v) }
    fun setSymbolsMainBottom(v: String) = viewModelScope.launch { settings.setSymbolsMainBottom(v) }
    fun setSymbolsSym(v: String) = viewModelScope.launch { settings.setSymbolsSym(v) }
    fun setSymbolsSym2(v: String) = viewModelScope.launch { settings.setSymbolsSym2(v) }
    fun setSymbolsSym3(v: String) = viewModelScope.launch { settings.setSymbolsSym3(v) }
    fun setSymbolsSym4(v: String) = viewModelScope.launch { settings.setSymbolsSym4(v) }
    fun setOpacity(v: Float) = viewModelScope.launch { settings.setKeyboardOpacity(v) }
    fun setFont(f: KeyboardFont) = viewModelScope.launch { settings.setKeyboardFont(f) }
    fun setActiveCustomLayout(id: String) = viewModelScope.launch { settings.setActiveCustomLayout(id) }

    /** Adds a starter layout and switches the keyboard to it. */
    fun createCustomLayout() = viewModelScope.launch {
        val existing = settings.customLayouts.first()
        val used = existing.map { it.name }.toSet()
        var n = existing.size + 1
        while ("Layout $n" in used) n++
        val layout = CustomLayout.create("Layout $n")
        settings.setCustomLayouts(existing + layout)
        settings.setActiveCustomLayout(layout.id)
    }

    fun deleteCustomLayout(id: String) = viewModelScope.launch {
        settings.setCustomLayouts(settings.customLayouts.first().filterNot { it.id == id })
        if (settings.activeCustomLayoutId.first() == id) settings.setActiveCustomLayout("")
    }

    fun renameCustomLayout(id: String, name: String) = updateLayout(id) { it.copy(name = name) }

    fun addRow(id: String) = updateLayout(id) { layout ->
        val width = layout.rows.lastOrNull()?.size ?: 3
        layout.withRows(layout.rows + listOf(List(width.coerceIn(1, 8)) { CustomKey() }))
    }

    fun removeRow(id: String, index: Int) = updateLayout(id) { layout ->
        layout.withRows(layout.rows.filterIndexed { i, _ -> i != index })
    }

    fun addKey(id: String, rowIndex: Int) = updateLayout(id) { layout ->
        val rows = layout.rows.toMutableList()
        val row = rows.getOrNull(rowIndex) ?: return@updateLayout layout
        if (row.size >= 10) return@updateLayout layout
        rows[rowIndex] = row + CustomKey()
        layout.copy(rows = rows)
    }

    fun removeKey(id: String, rowIndex: Int, keyIndex: Int) = updateLayout(id) { layout ->
        val rows = layout.rows.toMutableList()
        val row = rows.getOrNull(rowIndex) ?: return@updateLayout layout
        if (keyIndex !in row.indices) return@updateLayout layout
        rows[rowIndex] = row.filterIndexed { i, _ -> i != keyIndex }
        layout.withRows(rows)
    }

    fun updateKey(id: String, rowIndex: Int, keyIndex: Int, key: CustomKey) = updateLayout(id) { layout ->
        val rows = layout.rows.toMutableList()
        val row = rows.getOrNull(rowIndex) ?: return@updateLayout layout
        if (keyIndex !in row.indices) return@updateLayout layout
        rows[rowIndex] = row.toMutableList().also { it[keyIndex] = key }
        layout.copy(rows = rows)
    }

    fun addMacro(name: String, steps: List<MacroStep>) = viewModelScope.launch {
        val macros = settings.macros.first()
        val macro = Macro(id = Macro.newId(), name = name.ifBlank { "Macro ${macros.size + 1}" }, steps = steps)
        settings.setMacros(macros + macro)
    }

    fun deleteMacro(id: String) = viewModelScope.launch {
        settings.setMacros(settings.macros.first().filterNot { it.id == id })
    }

    private fun updateLayout(id: String, block: (CustomLayout) -> CustomLayout) = viewModelScope.launch {
        val layouts = settings.customLayouts.first()
        val index = layouts.indexOfFirst { it.id == id }
        if (index < 0) return@launch
        val updated = layouts.toMutableList()
        updated[index] = block(layouts[index])
        settings.setCustomLayouts(updated)
    }

    fun addSnippet(title: String, body: String) = viewModelScope.launch { snippetRepository.add(title, body) }
    fun updateSnippet(snippet: Snippet) = viewModelScope.launch { snippetRepository.update(snippet) }
    fun deleteSnippet(snippet: Snippet) = viewModelScope.launch { snippetRepository.delete(snippet) }
    fun resetAll() = viewModelScope.launch { settings.resetAll() }
}
