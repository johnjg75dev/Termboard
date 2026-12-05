package com.alphabitlabs.termboard.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alphabitlabs.termboard.data.repository.SettingsRepository
import com.alphabitlabs.termboard.data.repository.SnippetRepository
import com.alphabitlabs.termboard.domain.model.KeyboardLayoutType
import com.alphabitlabs.termboard.domain.model.KeyboardTheme
import com.alphabitlabs.termboard.domain.model.Snippet
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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

    init {
        viewModelScope.launch { snippetRepository.seedDefaultsIfEmpty() }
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
    fun addSnippet(title: String, body: String) = viewModelScope.launch { snippetRepository.add(title, body) }
    fun updateSnippet(snippet: Snippet) = viewModelScope.launch { snippetRepository.update(snippet) }
    fun deleteSnippet(snippet: Snippet) = viewModelScope.launch { snippetRepository.delete(snippet) }
    fun resetAll() = viewModelScope.launch { settings.resetAll() }
}
