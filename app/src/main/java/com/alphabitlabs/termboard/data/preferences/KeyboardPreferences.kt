package com.alphabitlabs.termboard.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.alphabitlabs.termboard.domain.model.KeyboardLayoutType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "termboard_prefs")

/**
 * Typed DataStore wrapper. Defaults match the original Java app so
 * existing users keep their layout/symbols after upgrading.
 */
class KeyboardPreferences(private val context: Context) {

    val sound: Flow<Boolean> = flow(PreferencesKeys.SOUND, false)
    val vibrate: Flow<Boolean> = flow(PreferencesKeys.VIBRATE, true)
    val vibrateMs: Flow<Int> = flow(PreferencesKeys.VIBRATE_MS, 1)
    val preview: Flow<Boolean> = flow(PreferencesKeys.PREVIEW, false)
    val borders: Flow<Boolean> = flow(PreferencesKeys.BORDERS, true)
    val topRowActions: Flow<Boolean> = flow(PreferencesKeys.TOP_ROW_ACTIONS, false)
    val notification: Flow<Boolean> = flow(PreferencesKeys.NOTIFICATION, false)
    val autoPairBrackets: Flow<Boolean> = flow(PreferencesKeys.AUTO_PAIR_BRACKETS, true)
    val oneHanded: Flow<Boolean> = flow(PreferencesKeys.ONE_HANDED, false)
    val floating: Flow<Boolean> = flow(PreferencesKeys.FLOATING, false)
    val firstStart: Flow<Boolean> = flow(PreferencesKeys.FIRST_START, true)

    val themeId: Flow<String> = flow(PreferencesKeys.THEME_ID, "material_dark")
    val customBg: Flow<Long> = flow(PreferencesKeys.CUSTOM_BG, 0xFF263238L)
    val customFg: Flow<Long> = flow(PreferencesKeys.CUSTOM_FG, 0xFFFFFFFFL)
    val layout: Flow<KeyboardLayoutType> = flow(PreferencesKeys.LAYOUT, 0) { KeyboardLayoutType.fromId(it) }
    val sizePortrait: Flow<Int> = flow(PreferencesKeys.SIZE_PORTRAIT, 40)
    val sizeLandscape: Flow<Int> = flow(PreferencesKeys.SIZE_LANDSCAPE, 70)
    val fontSize: Flow<Float> = flow(PreferencesKeys.FONT_SIZE, 18f)

    val symbolsMain: Flow<String> = flow(PreferencesKeys.SYMBOLS_MAIN, "`1234567890-=")
    val symbolsMain2: Flow<String> = flow(PreferencesKeys.SYMBOLS_MAIN_2, "")
    val symbolsMainBottom: Flow<String> = flow(PreferencesKeys.SYMBOLS_MAIN_BOTTOM, "\\?,\":;.'")
    val symbolsSym: Flow<String> = flow(PreferencesKeys.SYMBOLS_SYM, "~!@#\$%^&*()_+")
    val symbolsSym2: Flow<String> = flow(PreferencesKeys.SYMBOLS_SYM_2, "\\|/[]{}<>:")
    val symbolsSym3: Flow<String> = flow(PreferencesKeys.SYMBOLS_SYM_3, "")
    val symbolsSym4: Flow<String> = flow(PreferencesKeys.SYMBOLS_SYM_4, "")

    val recentEmoji: Flow<String> = flow(PreferencesKeys.RECENT_EMOJI, "")

    val keyboardOpacity: Flow<Float> = flow(PreferencesKeys.KEYBOARD_OPACITY, 1f)
    val keyboardFont: Flow<String> = flow(PreferencesKeys.KEYBOARD_FONT, "monospace")
    val customLayouts: Flow<String> = flow(PreferencesKeys.CUSTOM_LAYOUTS, "")
    val macros: Flow<String> = flow(PreferencesKeys.MACROS, "")
    val activeCustomLayout: Flow<String> = flow(PreferencesKeys.ACTIVE_CUSTOM_LAYOUT, "")

    val agentEnabled: Flow<Boolean> = flow(PreferencesKeys.AGENT_ENABLED, false)
    val agentBaseUrl: Flow<String> = flow(PreferencesKeys.AGENT_BASE_URL, "")
    val agentApiKey: Flow<String> = flow(PreferencesKeys.AGENT_API_KEY, "")
    val agentModel: Flow<String> = flow(PreferencesKeys.AGENT_MODEL, "")
    val agentTemperature: Flow<Float> = flow(PreferencesKeys.AGENT_TEMPERATURE, 0.3f)
    val agentSystemPrompt: Flow<String> = flow(
        PreferencesKeys.AGENT_SYSTEM_PROMPT,
        "You are Termboard's built-in assistant, living inside an Android keyboard. " +
            "Keep answers short: they are shown in a small panel next to the keyboard.",
    )
    val agentToolsEnabled: Flow<Boolean> = flow(PreferencesKeys.AGENT_TOOLS_ENABLED, false)
    val agentVisionEnabled: Flow<Boolean> = flow(PreferencesKeys.AGENT_VISION_ENABLED, false)
    val agentAutoApprove: Flow<Boolean> = flow(PreferencesKeys.AGENT_AUTO_APPROVE, false)
    val agentPreset: Flow<String> = flow(PreferencesKeys.AGENT_PRESET, "custom")

    private fun <T> flow(key: androidx.datastore.preferences.core.Preferences.Key<T>, default: T): Flow<T> =
        context.dataStore.data.map { it[key] ?: default }

    private fun <T> flow(key: androidx.datastore.preferences.core.Preferences.Key<Int>, default: Int, mapper: (Int) -> T): Flow<T> =
        context.dataStore.data.map { mapper(it[key] ?: default) }

    suspend fun setSound(v: Boolean) = edit(PreferencesKeys.SOUND, v)
    suspend fun setVibrate(v: Boolean) = edit(PreferencesKeys.VIBRATE, v)
    suspend fun setVibrateMs(v: Int) = edit(PreferencesKeys.VIBRATE_MS, v)
    suspend fun setPreview(v: Boolean) = edit(PreferencesKeys.PREVIEW, v)
    suspend fun setBorders(v: Boolean) = edit(PreferencesKeys.BORDERS, v)
    suspend fun setTopRowActions(v: Boolean) = edit(PreferencesKeys.TOP_ROW_ACTIONS, v)
    suspend fun setNotification(v: Boolean) = edit(PreferencesKeys.NOTIFICATION, v)
    suspend fun setAutoPairBrackets(v: Boolean) = edit(PreferencesKeys.AUTO_PAIR_BRACKETS, v)
    suspend fun setOneHanded(v: Boolean) = edit(PreferencesKeys.ONE_HANDED, v)
    suspend fun setFloating(v: Boolean) = edit(PreferencesKeys.FLOATING, v)
    suspend fun setFirstStart(v: Boolean) = edit(PreferencesKeys.FIRST_START, v)
    suspend fun setThemeId(v: String) = edit(PreferencesKeys.THEME_ID, v)
    suspend fun setCustomColors(bg: Long, fg: Long) {
        context.dataStore.edit { it[PreferencesKeys.CUSTOM_BG] = bg; it[PreferencesKeys.CUSTOM_FG] = fg }
    }
    suspend fun setLayout(v: KeyboardLayoutType) = edit(PreferencesKeys.LAYOUT, v.id)
    suspend fun setSizePortrait(v: Int) = edit(PreferencesKeys.SIZE_PORTRAIT, v)
    suspend fun setSizeLandscape(v: Int) = edit(PreferencesKeys.SIZE_LANDSCAPE, v)
    suspend fun setFontSize(v: Float) = edit(PreferencesKeys.FONT_SIZE, v)
    suspend fun setSymbolsMain(v: String) = edit(PreferencesKeys.SYMBOLS_MAIN, v)
    suspend fun setSymbolsMain2(v: String) = edit(PreferencesKeys.SYMBOLS_MAIN_2, v)
    suspend fun setSymbolsMainBottom(v: String) = edit(PreferencesKeys.SYMBOLS_MAIN_BOTTOM, v)
    suspend fun setSymbolsSym(v: String) = edit(PreferencesKeys.SYMBOLS_SYM, v)
    suspend fun setSymbolsSym2(v: String) = edit(PreferencesKeys.SYMBOLS_SYM_2, v)
    suspend fun setSymbolsSym3(v: String) = edit(PreferencesKeys.SYMBOLS_SYM_3, v)
    suspend fun setSymbolsSym4(v: String) = edit(PreferencesKeys.SYMBOLS_SYM_4, v)
    suspend fun setRecentEmoji(v: String) = edit(PreferencesKeys.RECENT_EMOJI, v)
    suspend fun setKeyboardOpacity(v: Float) = edit(PreferencesKeys.KEYBOARD_OPACITY, v)
    suspend fun setKeyboardFont(v: String) = edit(PreferencesKeys.KEYBOARD_FONT, v)
    suspend fun setCustomLayouts(v: String) = edit(PreferencesKeys.CUSTOM_LAYOUTS, v)
    suspend fun setMacros(v: String) = edit(PreferencesKeys.MACROS, v)
    suspend fun setActiveCustomLayout(v: String) = edit(PreferencesKeys.ACTIVE_CUSTOM_LAYOUT, v)
    suspend fun setAgentEnabled(v: Boolean) = edit(PreferencesKeys.AGENT_ENABLED, v)
    suspend fun setAgentBaseUrl(v: String) = edit(PreferencesKeys.AGENT_BASE_URL, v.trim())
    suspend fun setAgentApiKey(v: String) = edit(PreferencesKeys.AGENT_API_KEY, v.trim())
    suspend fun setAgentModel(v: String) = edit(PreferencesKeys.AGENT_MODEL, v.trim())
    suspend fun setAgentTemperature(v: Float) = edit(PreferencesKeys.AGENT_TEMPERATURE, v)
    suspend fun setAgentSystemPrompt(v: String) = edit(PreferencesKeys.AGENT_SYSTEM_PROMPT, v)
    suspend fun setAgentToolsEnabled(v: Boolean) = edit(PreferencesKeys.AGENT_TOOLS_ENABLED, v)
    suspend fun setAgentVisionEnabled(v: Boolean) = edit(PreferencesKeys.AGENT_VISION_ENABLED, v)
    suspend fun setAgentAutoApprove(v: Boolean) = edit(PreferencesKeys.AGENT_AUTO_APPROVE, v)
    suspend fun setAgentPreset(v: String) = edit(PreferencesKeys.AGENT_PRESET, v)

    suspend fun resetAllToDefault() {
        context.dataStore.edit { it.clear() }
    }

    private suspend fun <T> edit(key: androidx.datastore.preferences.core.Preferences.Key<T>, value: T) {
        context.dataStore.edit { it[key] = value }
    }
}
