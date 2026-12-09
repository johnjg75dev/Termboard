package com.alphabitlabs.termboard.ui.keyboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.alphabitlabs.termboard.data.repository.SettingsRepository
import com.alphabitlabs.termboard.data.repository.SnippetRepository
import com.alphabitlabs.termboard.domain.model.CustomLayout
import com.alphabitlabs.termboard.domain.model.KeyAction
import com.alphabitlabs.termboard.domain.model.KeyActionType
import com.alphabitlabs.termboard.domain.model.KeyDefinition
import com.alphabitlabs.termboard.domain.model.KeyboardLayer
import com.alphabitlabs.termboard.domain.model.KeyboardLayoutType
import com.alphabitlabs.termboard.domain.model.KeyboardTheme
import com.alphabitlabs.termboard.domain.model.KeyboardUiState
import com.alphabitlabs.termboard.domain.model.Macro
import com.alphabitlabs.termboard.domain.model.MacroStepKind
import com.alphabitlabs.termboard.domain.model.ModifierState
import com.alphabitlabs.termboard.layout.CustomLayoutBuilder
import com.alphabitlabs.termboard.layout.KeyCode
import com.alphabitlabs.termboard.layout.Layouts
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Drives the keyboard: builds rows, toggles modifiers/layers and emits
 * one-shot [KeyboardEvent]s that the IME turns into InputConnection calls.
 *
 * Contains no Android view code, so the whole state machine is unit-testable.
 */
class KeyboardViewModel(
    private val settings: SettingsRepository,
    private val snippetRepository: SnippetRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(KeyboardUiState())
    val state: StateFlow<KeyboardUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<KeyboardEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<KeyboardEvent> = _events.asSharedFlow()

    /** Set by the IME — reads the system clipboard when the CLIP layer opens. */
    var clipboardReader: (() -> String?)? = null

    private var layoutType = KeyboardLayoutType.QWERTY
    private var activeCustomLayoutId = ""
    private var agentPanelOpen = false
    private var customLayouts: List<CustomLayout> = emptyList()
    private var topRowActions = false
    private var symbolsMain = "`1234567890-="
    private var symbolsMain2 = ""
    private var symbolsMainBottom = "\\?,\":;.'"
    private var symbolsSym = "~!@#\$%^&*()_+"
    private var symbolsSym2 = "\\|/[]{}<>:"
    private var symbolsSym3 = ""
    private var symbolsSym4 = ""

    init {
        settings.layoutType.collectInto { layoutType = it; rebuild() }
        settings.theme.collectInto { theme: KeyboardTheme -> update { copy(theme = theme) } }
        settings.preview.collectInto { v -> update { copy(preview = v) } }
        settings.borders.collectInto { v -> update { copy(borders = v) } }
        settings.sound.collectInto { v -> update { copy(sound = v) } }
        settings.vibrate.collectInto { v -> update { copy(vibrate = v) } }
        settings.vibrateMs.collectInto { v -> update { copy(vibrateMs = v) } }
        settings.autoPairBrackets.collectInto { v -> update { copy(autoPairBrackets = v) } }
        settings.sizePortrait.collectInto { v -> update { copy(heightPercentPortrait = v) } }
        settings.sizeLandscape.collectInto { v -> update { copy(heightPercentLandscape = v) } }
        settings.fontSize.collectInto { v -> update { copy(fontSizeSp = v) } }
        settings.oneHanded.collectInto { v -> update { copy(oneHanded = v) } }
        settings.topRowActions.collectInto { v -> topRowActions = v; rebuild() }
        settings.keyboardOpacity.collectInto { v -> update { copy(opacity = v) } }
        settings.agentEnabled.collectInto { enabled ->
            update { copy(agentEnabled = enabled, agentPanelOpen = if (enabled) agentPanelOpen else false) }
            rebuild()
        }
        settings.keyboardFont.collectInto { v -> update { copy(font = v) } }
        settings.macros.collectInto { list -> update { copy(macros = list) } }
        settings.customLayouts.collectInto { list ->
            customLayouts = list
            val resolved = _state.value.customLayout?.let { active -> list.firstOrNull { it.id == active.id } }
                ?: list.firstOrNull { it.id == activeCustomLayoutId }
            update { copy(customLayouts = list, customLayout = resolved) }
            rebuild()
        }
        settings.activeCustomLayoutId.collectInto { id ->
            activeCustomLayoutId = id
            val resolved = customLayouts.firstOrNull { it.id == id }
            if (_state.value.customLayout?.id != resolved?.id) {
                update { copy(customLayout = resolved) }
                rebuild()
            }
        }
        settings.symbolsMain.collectInto { v -> symbolsMain = v; rebuild() }
        settings.symbolsMain2.collectInto { v -> symbolsMain2 = v; rebuild() }
        settings.symbolsMainBottom.collectInto { v -> symbolsMainBottom = v; rebuild() }
        settings.symbolsSym.collectInto { v -> symbolsSym = v; rebuild() }
        settings.symbolsSym2.collectInto { v -> symbolsSym2 = v; rebuild() }
        settings.symbolsSym3.collectInto { v -> symbolsSym3 = v; rebuild() }
        settings.symbolsSym4.collectInto { v -> symbolsSym4 = v; rebuild() }
        snippetRepository.snippets.collectInto { list -> update { copy(snippets = list) }; rebuild() }
        settings.recentEmoji.collectInto { list ->
            update { copy(recentEmoji = list) }
            if (_state.value.layer == KeyboardLayer.EMOJI) rebuild()
        }
        rebuild()
    }

    val isShiftActive: Boolean get() = _state.value.modifiers.shift
    val isCtrlActive: Boolean get() = _state.value.modifiers.ctrl

    /** NEW: adapt to the editor — show the numeric pad for number/phone fields. */
    fun onEditorInputType(inputType: Int) {
        val cls = inputType and android.text.InputType.TYPE_MASK_CLASS
        val numeric = cls == android.text.InputType.TYPE_CLASS_NUMBER ||
            cls == android.text.InputType.TYPE_CLASS_PHONE
        val target = if (numeric) KeyboardLayer.NUMERIC else KeyboardLayer.NORMAL
        if (_state.value.layer == target) return
        update { copy(layer = target) }
        rebuild()
    }

    fun onKey(key: KeyDefinition) {
        // Keys of a user-defined layout carry their own action (text, special
        // key, modifier, macro, layout switch or trackpad) and bypass the
        // built-in key code handling entirely.
        key.action?.let { action ->
            runAction(action)
            return
        }
        // An unassigned custom key (no action, no code, no text) has nothing to
        // send: without this guard it would commit a NUL character.
        if (key.code == 0 && key.outputText.isNullOrEmpty()) return
        when (key.code) {
            KeyCode.SHIFT -> toggleShift()
            KeyCode.CTRL -> toggleCtrl()
            KeyCode.SYM -> switchLayerFromSym()
            KeyCode.EMOJI -> showLayer(KeyboardLayer.EMOJI)
            KeyCode.ALPHA -> showLayer(KeyboardLayer.NORMAL)
            KeyCode.REFRESH_CLIPBOARD -> refreshClipboard()
            KeyCode.AGENT -> toggleAgentPanel()
            else -> {
                val emoji = key.outputText
                if (_state.value.layer == KeyboardLayer.EMOJI && !emoji.isNullOrEmpty()) {
                    // Emoji are committed verbatim and feed the recents row;
                    // they are never treated as modifier-consuming keys.
                    _events.tryEmit(KeyboardEvent.CommitText(emoji))
                    viewModelScope.launch { settings.addRecentEmoji(emoji) }
                } else {
                    _events.tryEmit(KeyboardEvent.KeyPressed(key, _state.value.modifiers))
                    update { copy(modifiers = modifiers.consumeShift().consumeCtrl()) }
                }
            }
        }
    }

    /** Called by the IME when a new editor session starts. */
    fun resetTransientState() {
        update { copy(modifiers = ModifierState()) }
    }

    /** Long-press: locks modifiers, opens the numeric pad, hides keyboard, IME picker. */
    fun onKeyLongPress(key: KeyDefinition) {
        key.longPressAction?.let { action ->
            runAction(action)
            return
        }
        when (key.code) {
            KeyCode.EMOJI -> showLayer(KeyboardLayer.CLIPBOARD)
            KeyCode.SHIFT -> update {
                val locked = !modifiers.shiftLock
                copy(modifiers = modifiers.copy(shift = locked, shiftLock = locked))
            }
            KeyCode.CTRL -> update {
                val locked = !modifiers.ctrlLock
                copy(modifiers = modifiers.copy(ctrl = locked, ctrlLock = locked))
            }
            KeyCode.SYM -> { update { copy(layer = KeyboardLayer.NUMERIC) }; rebuild() }
            KeyCode.ESCAPE -> _events.tryEmit(KeyboardEvent.HideKeyboard)
            KeyCode.SPACE -> _events.tryEmit(KeyboardEvent.ShowImePicker)
            KeyCode.AGENT -> _events.tryEmit(KeyboardEvent.OpenAgentSettings)
            else -> Unit
        }
    }

    fun onLongPressOption(text: String) {
        _events.tryEmit(KeyboardEvent.CommitText(text))
        update { copy(modifiers = modifiers.consumeShift().consumeCtrl()) }
    }

    fun toggleShift() = update {
        if (modifiers.shiftLock) copy(modifiers = ModifierState())
        else copy(modifiers = modifiers.copy(shift = !modifiers.shift))
    }

    fun toggleCtrl() = update {
        if (modifiers.ctrlLock) copy(modifiers = ModifierState())
        else copy(modifiers = modifiers.copy(ctrl = !modifiers.ctrl))
    }

    fun switchLayerFromSym() {
        val next = when (_state.value.layer) {
            KeyboardLayer.NORMAL ->
                if (_state.value.modifiers.ctrl) KeyboardLayer.CLIPBOARD else KeyboardLayer.SYMBOL
            else -> KeyboardLayer.NORMAL
        }
        showLayer(next)
    }

    /** Shows [layer], clearing latched modifiers and refreshing the clipboard when needed. */
    fun showLayer(layer: KeyboardLayer) {
        update { copy(layer = layer, modifiers = ModifierState()) }
        if (layer == KeyboardLayer.CLIPBOARD) {
            update { copy(clipboardText = clipboardReader?.invoke()) }
        }
        rebuild()
    }

    fun refreshClipboard() {
        if (_state.value.layer != KeyboardLayer.CLIPBOARD) return
        update { copy(clipboardText = clipboardReader?.invoke()) }
        rebuild()
    }

    /**
     * Shows or hides the AI panel. The panel shares the IME window with the keys:
     * beside them in landscape, above them in portrait.
     */
    fun toggleAgentPanel() {
        if (!_state.value.agentEnabled) return
        agentPanelOpen = !agentPanelOpen
        update { copy(agentPanelOpen = agentPanelOpen) }
    }

    fun closeAgentPanel() {
        agentPanelOpen = false
        update { copy(agentPanelOpen = false) }
    }

    fun rebuild() {
        val current = _state.value
        val top = Layouts.topRow(topRowActions, agentKey = current.agentEnabled)
        // A custom layout *is* the whole keyboard, so it replaces the built-in
        // letter rows (top row included). Symbol, clipboard, emoji and numeric
        // layers keep their own pads and fall back to the custom layout when the
        // user returns to the letters.
        val custom = current.customLayout?.takeIf { current.layer == KeyboardLayer.NORMAL }
        val rows = if (custom != null) {
            CustomLayoutBuilder.build(custom)
        } else when (current.layer) {
            KeyboardLayer.NORMAL -> listOf(top) +
                Layouts.normalLayout(layoutType, symbolsMain, symbolsMain2, symbolsMainBottom)
            KeyboardLayer.SYMBOL -> listOf(top) +
                Layouts.symbolLayout(symbolsSym, symbolsSym2, symbolsSym3, symbolsSym4, symbolsMainBottom)
            KeyboardLayer.CLIPBOARD -> listOf(top) +
                Layouts.clipboardLayout(current.clipboardText, current.snippets)
            KeyboardLayer.NUMERIC -> listOf(top) + Layouts.numericLayout()
            KeyboardLayer.EMOJI -> listOf(top) + Layouts.emojiLayout(current.recentEmoji)
        }
        update { copy(rows = rows) }
    }

    /**
     * Executes a custom-key action.
     *
     * `KEY` actions go through the same [KeyboardEvent.KeyPressed] path as the
     * built-in keys, which is what lets macros and custom buttons move the
     * cursor (arrows, Home/End, Page Up/Down) and not just type text.
     */
    fun runAction(action: KeyAction) {
        when (action.type) {
            KeyActionType.NONE -> Unit
            KeyActionType.TEXT -> if (action.value.isNotEmpty()) {
                _events.tryEmit(KeyboardEvent.CommitText(action.value))
                update { copy(modifiers = modifiers.consumeShift().consumeCtrl()) }
            }
            KeyActionType.KEY -> {
                val code = action.value.toIntOrNull() ?: return
                _events.tryEmit(KeyboardEvent.KeyPressed(KeyDefinition(code = code), _state.value.modifiers))
                update { copy(modifiers = modifiers.consumeShift().consumeCtrl()) }
            }
            KeyActionType.MODIFIER -> when (action.value.lowercase()) {
                "shift" -> toggleShift()
                "ctrl" -> toggleCtrl()
            }
            KeyActionType.MACRO -> playMacro(_state.value.macros.firstOrNull { it.id == action.value })
            KeyActionType.NEXT_LAYOUT -> cycleLayout(1)
            KeyActionType.PREV_LAYOUT -> cycleLayout(-1)
            // Taps on the trackpad are delivered by TouchpadKey itself.
            KeyActionType.TOUCHPAD -> Unit
        }
    }

    /** Replays a recorded macro: text steps commit, key steps press, pauses wait. */
    fun playMacro(macro: Macro?) {
        if (macro == null || macro.steps.isEmpty()) return
        viewModelScope.launch {
            macro.steps.forEach { step ->
                if (step.delayMs > 0) delay(step.delayMs.toLong())
                when (step.kind) {
                    MacroStepKind.TEXT -> if (step.value.isNotEmpty()) {
                        _events.tryEmit(KeyboardEvent.CommitText(step.value))
                    }
                    MacroStepKind.KEY -> step.value.toIntOrNull()?.let { code ->
                        _events.tryEmit(KeyboardEvent.KeyPressed(KeyDefinition(code = code), ModifierState()))
                    }
                    MacroStepKind.PAUSE -> Unit
                }
            }
        }
    }

    /**
     * Switches to the next (or previous) keyboard layout: the built-in layouts
     * and the user's custom layouts form one ring, so a horizontal swipe on the
     * keyboard reaches everything.
     */
    fun cycleLayout(direction: Int) {
        if (direction == 0) return
        val builtIns = KeyboardLayoutType.entries
        val customs = _state.value.customLayouts
        val total = builtIns.size + customs.size
        if (total == 0) return

        val currentIndex = _state.value.customLayout?.let { active ->
            customs.indexOfFirst { it.id == active.id }.takeIf { it >= 0 }?.plus(builtIns.size)
        } ?: builtIns.indexOf(_state.value.layoutType).coerceAtLeast(0)

        val next = ((currentIndex + direction) % total + total) % total
        if (next < builtIns.size) {
            val type = builtIns[next]
            activeCustomLayoutId = ""
            update { copy(layoutType = type, customLayout = null, layer = KeyboardLayer.NORMAL, modifiers = ModifierState()) }
            viewModelScope.launch {
                settings.setActiveCustomLayout("")
                settings.setLayout(type)
            }
        } else {
            val layout = customs[next - builtIns.size]
            activeCustomLayoutId = layout.id
            update { copy(customLayout = layout, layer = KeyboardLayer.NORMAL, modifiers = ModifierState()) }
            viewModelScope.launch { settings.setActiveCustomLayout(layout.id) }
        }
        rebuild()
    }

    private inline fun update(block: KeyboardUiState.() -> KeyboardUiState) {
        _state.value = _state.value.block()
    }

    private fun <T> Flow<T>.collectInto(block: (T) -> Unit) {
        viewModelScope.launch { collect { block(it) } }
    }

    class Factory(
        private val settings: SettingsRepository,
        private val snippets: SnippetRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            KeyboardViewModel(settings, snippets) as T
    }
}
