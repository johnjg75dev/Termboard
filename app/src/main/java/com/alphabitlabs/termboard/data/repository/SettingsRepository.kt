package com.alphabitlabs.termboard.data.repository

import com.alphabitlabs.termboard.data.codec.CustomLayoutCodec
import com.alphabitlabs.termboard.data.codec.MacroCodec
import com.alphabitlabs.termboard.data.preferences.KeyboardPreferences
import com.alphabitlabs.termboard.domain.model.AgentSettings
import com.alphabitlabs.termboard.domain.model.CustomLayout
import com.alphabitlabs.termboard.domain.model.KeyboardFont
import com.alphabitlabs.termboard.domain.model.KeyboardLayoutType
import com.alphabitlabs.termboard.domain.model.KeyboardSettings
import com.alphabitlabs.termboard.domain.model.KeyboardTheme
import com.alphabitlabs.termboard.domain.model.Macro
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Single source of truth for keyboard settings. */
class SettingsRepository(private val prefs: KeyboardPreferences) {

    val theme: Flow<KeyboardTheme> = combine(prefs.themeId, prefs.customBg, prefs.customFg) { id, bg, fg ->
        if (id == "custom") KeyboardTheme.custom(bg, fg) else KeyboardTheme.byId(id)
    }
    val layoutType: Flow<KeyboardLayoutType> = prefs.layout
    val sound: Flow<Boolean> = prefs.sound
    val vibrate: Flow<Boolean> = prefs.vibrate
    val vibrateMs: Flow<Int> = prefs.vibrateMs
    val preview: Flow<Boolean> = prefs.preview
    val borders: Flow<Boolean> = prefs.borders
    val topRowActions: Flow<Boolean> = prefs.topRowActions
    val notification: Flow<Boolean> = prefs.notification
    val autoPairBrackets: Flow<Boolean> = prefs.autoPairBrackets
    val oneHanded: Flow<Boolean> = prefs.oneHanded
    val floating: Flow<Boolean> = prefs.floating
    val firstStart: Flow<Boolean> = prefs.firstStart
    val sizePortrait: Flow<Int> = prefs.sizePortrait
    val sizeLandscape: Flow<Int> = prefs.sizeLandscape
    val fontSize: Flow<Float> = prefs.fontSize
    val symbolsMain: Flow<String> = prefs.symbolsMain
    val symbolsMain2: Flow<String> = prefs.symbolsMain2
    val symbolsMainBottom: Flow<String> = prefs.symbolsMainBottom
    val symbolsSym: Flow<String> = prefs.symbolsSym
    val symbolsSym2: Flow<String> = prefs.symbolsSym2
    val symbolsSym3: Flow<String> = prefs.symbolsSym3
    val symbolsSym4: Flow<String> = prefs.symbolsSym4

    val keyboardOpacity: Flow<Float> = prefs.keyboardOpacity
    val keyboardFont: Flow<KeyboardFont> = prefs.keyboardFont.map { KeyboardFont.fromId(it) }

    /** User-defined whole-keyboard layouts, in the order the user created them. */
    val customLayouts: Flow<List<CustomLayout>> =
        prefs.customLayouts.map { CustomLayoutCodec.decode(it) }

    /** Recorded macros, addressable by id from custom keys. */
    val macros: Flow<List<Macro>> = prefs.macros.map { MacroCodec.decode(it) }

    /** Id of the custom layout in use for the letters layer ("" = built-in layout). */
    val activeCustomLayoutId: Flow<String> = prefs.activeCustomLayout

    /** Whether the in-keyboard assistant is enabled (drives the AI key). */
    val agentEnabled: Flow<Boolean> = prefs.agentEnabled

    /** In-keyboard agent configuration, combined for the settings screen and the panel. */
    val agent: Flow<AgentSettings> = combine(
        combine(agentEnabled, prefs.agentBaseUrl, prefs.agentApiKey, prefs.agentModel, prefs.agentTemperature) { enabled, url, key, model, temperature ->
            AgentPartial1(enabled, url, key, model, temperature)
        },
        combine(prefs.agentSystemPrompt, prefs.agentToolsEnabled, prefs.agentVisionEnabled, prefs.agentAutoApprove, prefs.agentPreset) { prompt, tools, vision, auto, preset ->
            AgentPartial2(prompt, tools, vision, auto, preset)
        },
    ) { p1, p2 ->
        AgentSettings(
            enabled = p1.enabled,
            baseUrl = p1.baseUrl,
            apiKey = p1.apiKey,
            model = p1.model,
            temperature = p1.temperature,
            systemPrompt = p2.systemPrompt,
            toolsEnabled = p2.toolsEnabled,
            visionEnabled = p2.visionEnabled,
            autoApprove = p2.autoApprove,
            presetId = p2.presetId,
        )
    }

    /** Recently used emoji, most recent first (persisted, never larger than the row). */
    val recentEmoji: Flow<List<String>> = prefs.recentEmoji.map { raw ->
        raw.split(RECENT_SEPARATOR).filter { it.isNotBlank() }
    }

    /** Everything in one snapshot — used by the settings screen. */
    val settings: Flow<KeyboardSettings> = combine(
        combine(theme, layoutType, sound, vibrate, vibrateMs) { theme, layout, sound, vibrate, vibrateMs ->
            Partial1(theme, layout, sound, vibrate, vibrateMs)
        },
        combine(preview, borders, topRowActions, notification, autoPairBrackets) { preview, borders, topRow, notif, pair ->
            Partial2(preview, borders, topRow, notif, pair)
        },
        combine(oneHanded, floating, sizePortrait, sizeLandscape, fontSize) { oneHanded, floating, sizeP, sizeL, font ->
            Partial3(oneHanded, floating, sizeP, sizeL, font)
        },
        combine(symbolsMain, symbolsMain2, symbolsMainBottom, symbolsSym, symbolsSym2) { a, b, c, d, e ->
            Partial4(a, b, c, d, e)
        },
        combine(symbolsSym3, symbolsSym4) { a, b -> Partial5(a, b) },
    ) { p1, p2, p3, p4, p5 ->
        KeyboardSettings(
            theme = p1.theme, layoutType = p1.layout, sound = p1.sound, vibrate = p1.vibrate,
            vibrateMs = p1.vibrateMs, preview = p2.preview, borders = p2.borders,
            topRowActions = p2.topRow, notification = p2.notification,
            autoPairBrackets = p2.autoPair, oneHanded = p3.oneHanded, floating = p3.floating,
            sizePortrait = p3.sizePortrait, sizeLandscape = p3.sizeLandscape,
            fontSize = p3.fontSize, symbolsMain = p4.main, symbolsMain2 = p4.main2,
            symbolsMainBottom = p4.mainBottom, symbolsSym = p4.sym, symbolsSym2 = p4.sym2,
            symbolsSym3 = p5.sym3, symbolsSym4 = p5.sym4,
        )
    }

    suspend fun setSound(v: Boolean) = prefs.setSound(v)
    suspend fun setVibrate(v: Boolean) = prefs.setVibrate(v)
    suspend fun setVibrateMs(v: Int) = prefs.setVibrateMs(v)
    suspend fun setPreview(v: Boolean) = prefs.setPreview(v)
    suspend fun setBorders(v: Boolean) = prefs.setBorders(v)
    suspend fun setTopRowActions(v: Boolean) = prefs.setTopRowActions(v)
    suspend fun setNotification(v: Boolean) = prefs.setNotification(v)
    suspend fun setAutoPairBrackets(v: Boolean) = prefs.setAutoPairBrackets(v)
    suspend fun setOneHanded(v: Boolean) = prefs.setOneHanded(v)
    suspend fun setFloating(v: Boolean) = prefs.setFloating(v)
    suspend fun setFirstStart(v: Boolean) = prefs.setFirstStart(v)
    suspend fun setThemeId(v: String) = prefs.setThemeId(v)
    suspend fun setCustomColors(bg: Long, fg: Long) = prefs.setCustomColors(bg, fg)
    suspend fun setLayout(v: KeyboardLayoutType) = prefs.setLayout(v)
    suspend fun setSizePortrait(v: Int) = prefs.setSizePortrait(v)
    suspend fun setSizeLandscape(v: Int) = prefs.setSizeLandscape(v)
    suspend fun setFontSize(v: Float) = prefs.setFontSize(v)
    suspend fun setSymbolsMain(v: String) = prefs.setSymbolsMain(v)
    suspend fun setSymbolsMain2(v: String) = prefs.setSymbolsMain2(v)
    suspend fun setSymbolsMainBottom(v: String) = prefs.setSymbolsMainBottom(v)
    suspend fun setSymbolsSym(v: String) = prefs.setSymbolsSym(v)
    suspend fun setSymbolsSym2(v: String) = prefs.setSymbolsSym2(v)
    suspend fun setSymbolsSym3(v: String) = prefs.setSymbolsSym3(v)
    suspend fun setSymbolsSym4(v: String) = prefs.setSymbolsSym4(v)
    suspend fun setKeyboardOpacity(v: Float) =
        prefs.setKeyboardOpacity(v.coerceIn(KeyboardTheme.MIN_OPACITY, 1f))
    suspend fun setKeyboardFont(v: KeyboardFont) = prefs.setKeyboardFont(v.id)
    suspend fun setCustomLayouts(layouts: List<CustomLayout>) =
        prefs.setCustomLayouts(CustomLayoutCodec.encode(layouts))
    suspend fun setMacros(macros: List<Macro>) = prefs.setMacros(MacroCodec.encode(macros))
    suspend fun setActiveCustomLayout(id: String) = prefs.setActiveCustomLayout(id)

    suspend fun setAgentEnabled(v: Boolean) = prefs.setAgentEnabled(v)
    suspend fun setAgentBaseUrl(v: String) = prefs.setAgentBaseUrl(v)
    suspend fun setAgentApiKey(v: String) = prefs.setAgentApiKey(v)
    suspend fun setAgentModel(v: String) = prefs.setAgentModel(v)
    suspend fun setAgentTemperature(v: Float) = prefs.setAgentTemperature(v.coerceIn(0f, 2f))
    suspend fun setAgentSystemPrompt(v: String) = prefs.setAgentSystemPrompt(v)
    suspend fun setAgentToolsEnabled(v: Boolean) = prefs.setAgentToolsEnabled(v)
    suspend fun setAgentVisionEnabled(v: Boolean) = prefs.setAgentVisionEnabled(v)
    suspend fun setAgentAutoApprove(v: Boolean) = prefs.setAgentAutoApprove(v)
    suspend fun setAgentPreset(v: String) = prefs.setAgentPreset(v)

    /** Moves [emoji] to the front of the recents row, keeping it duplicate-free. */
    suspend fun addRecentEmoji(emoji: String) {
        if (emoji.isBlank()) return
        val current = prefs.recentEmoji.first()
            .split(RECENT_SEPARATOR)
            .filter { it.isNotBlank() }
        val updated = (listOf(emoji) + current).distinct().take(MAX_RECENT_EMOJI)
        if (updated != current) prefs.setRecentEmoji(updated.joinToString(RECENT_SEPARATOR))
    }

    suspend fun resetAll() = prefs.resetAllToDefault()
}

private const val RECENT_SEPARATOR = "\u001F"
private const val MAX_RECENT_EMOJI = 8

private data class Partial1(
    val theme: KeyboardTheme, val layout: KeyboardLayoutType, val sound: Boolean,
    val vibrate: Boolean, val vibrateMs: Int,
)

private data class Partial2(
    val preview: Boolean, val borders: Boolean, val topRow: Boolean,
    val notification: Boolean, val autoPair: Boolean,
)

private data class Partial3(
    val oneHanded: Boolean, val floating: Boolean, val sizePortrait: Int,
    val sizeLandscape: Int, val fontSize: Float,
)

private data class Partial4(
    val main: String, val main2: String, val mainBottom: String,
    val sym: String, val sym2: String,
)

private data class Partial5(val sym3: String, val sym4: String)

private data class AgentPartial1(
    val enabled: Boolean,
    val baseUrl: String,
    val apiKey: String,
    val model: String,
    val temperature: Float,
)

private data class AgentPartial2(
    val systemPrompt: String,
    val toolsEnabled: Boolean,
    val visionEnabled: Boolean,
    val autoApprove: Boolean,
    val presetId: String,
)
