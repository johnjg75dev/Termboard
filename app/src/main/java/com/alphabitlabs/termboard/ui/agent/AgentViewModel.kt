package com.alphabitlabs.termboard.ui.agent

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alphabitlabs.termboard.agent.AgentConfig
import com.alphabitlabs.termboard.agent.AgentEngine
import com.alphabitlabs.termboard.agent.OpenAiTransport
import com.alphabitlabs.termboard.data.repository.SettingsRepository
import com.alphabitlabs.termboard.domain.model.AgentSettings
import com.alphabitlabs.termboard.ime.AgentTools
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Holds the in-keyboard chat.
 *
 * Lives in the IME's ViewModelStore next to `KeyboardViewModel`, so the chat
 * survives keyboard hide/show during one IME session. The draft is *not* typed
 * through the system IME (an IME cannot be its own input client): while the
 * composer is active, the IME routes its own key events here instead of to the
 * app — see `TermboardIME.handleEvent`.
 */
class AgentViewModel(
    settings: SettingsRepository,
    transport: OpenAiTransport = OpenAiTransport(),
) : ViewModel() {

    private val agentSettings = MutableStateFlow(AgentSettings())

    private val engine = AgentEngine(
        scope = viewModelScope,
        transport = transport,
        tools = AgentTools,
        config = { AgentConfig.from(agentSettings.value) },
    )

    val chat = engine.state

    val settings: StateFlow<AgentSettings> = agentSettings.asStateFlow()

    /** True while the accessibility bridge can act on the screen. */
    val toolsConnected: StateFlow<Boolean> = AgentTools.connected

    private val _draft = MutableStateFlow("")
    val draft: StateFlow<String> = _draft.asStateFlow()

    private val _inputActive = MutableStateFlow(false)

    /** True when the keyboard's keys are feeding the composer instead of the app. */
    val inputActive: StateFlow<Boolean> = _inputActive.asStateFlow()

    init {
        viewModelScope.launch {
            settings.agent.collect { agentSettings.value = it }
        }
    }

    /* ------------------------------------------------------------- composer */

    fun startInput() {
        _inputActive.value = true
    }

    fun stopInput() {
        _inputActive.value = false
    }

    fun append(text: String) {
        if (text.isEmpty()) return
        if (_draft.value.length + text.length > MAX_DRAFT) return
        _draft.value += text
    }

    fun backspace() {
        _draft.value = _draft.value.dropLast(1)
    }

    fun clearDraft() {
        _draft.value = ""
    }

    /** Sends the draft and drops out of composer mode. */
    fun send() {
        val prompt = _draft.value.trim()
        if (prompt.isEmpty()) return
        _inputActive.value = false
        _draft.value = ""
        engine.send(prompt)
    }

    /* ------------------------------------------------------------ controls */

    fun stop() = engine.stop()

    fun approve() = engine.approve()

    fun deny() = engine.deny()

    fun clearChat() = engine.clear()

    fun isInputActive(): Boolean = _inputActive.value

    private companion object {
        const val MAX_DRAFT = 4_000
    }
}
