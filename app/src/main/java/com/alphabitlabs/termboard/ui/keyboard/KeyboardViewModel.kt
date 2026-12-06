package com.alphabitlabs.termboard.ui.keyboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.alphabitlabs.termboard.data.repository.SettingsRepository
import com.alphabitlabs.termboard.data.repository.SnippetRepository
import com.alphabitlabs.termboard.domain.model.KeyDefinition
import com.alphabitlabs.termboard.domain.model.KeyboardLayer
import com.alphabitlabs.termboard.domain.model.KeyboardLayoutType
import com.alphabitlabs.termboard.domain.model.KeyboardTheme
import com.alphabitlabs.termboard.domain.model.KeyboardUiState
import com.alphabitlabs.termboard.domain.model.ModifierState
import com.alphabitlabs.termboard.layout.KeyCode
import com.alphabitlabs.termboard.layout.Layouts
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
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
        when (key.code) {
            KeyCode.SHIFT -> toggleShift()
            KeyCode.CTRL -> toggleCtrl()
            KeyCode.SYM -> switchLayerFromSym()
            KeyCode.EMOJI -> showLayer(KeyboardLayer.EMOJI)
            KeyCode.ALPHA -> showLayer(KeyboardLayer.NORMAL)
            KeyCode.REFRESH_CLIPBOARD -> refreshClipboard()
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

    fun rebuild() {
        val current = _state.value
        val top = Layouts.topRow(topRowActions)
        val rows = when (current.layer) {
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
