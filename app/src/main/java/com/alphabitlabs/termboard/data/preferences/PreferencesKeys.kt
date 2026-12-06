package com.alphabitlabs.termboard.data.preferences

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey

/** DataStore keys — replaces the old SharedPreferences wrapper. */
object PreferencesKeys {
    val SOUND = booleanPreferencesKey("sound")
    val VIBRATE = booleanPreferencesKey("vibrate")
    val VIBRATE_MS = intPreferencesKey("vibrate_ms")
    val PREVIEW = booleanPreferencesKey("preview")
    val BORDERS = booleanPreferencesKey("borders")
    val TOP_ROW_ACTIONS = booleanPreferencesKey("top_row_actions")
    val NOTIFICATION = booleanPreferencesKey("notification")
    val AUTO_PAIR_BRACKETS = booleanPreferencesKey("auto_pair_brackets")
    val ONE_HANDED = booleanPreferencesKey("one_handed")
    val FLOATING = booleanPreferencesKey("floating")
    val FIRST_START = booleanPreferencesKey("first_start")

    val THEME_ID = stringPreferencesKey("theme_id")
    val CUSTOM_BG = longPreferencesKey("custom_bg")
    val CUSTOM_FG = longPreferencesKey("custom_fg")
    val LAYOUT = intPreferencesKey("layout")
    val SIZE_PORTRAIT = intPreferencesKey("size_portrait")
    val SIZE_LANDSCAPE = intPreferencesKey("size_landscape")
    val FONT_SIZE = floatPreferencesKey("font_size")

    val SYMBOLS_MAIN = stringPreferencesKey("input_symbols_main")
    val SYMBOLS_MAIN_2 = stringPreferencesKey("input_symbols_main_2")
    val SYMBOLS_MAIN_BOTTOM = stringPreferencesKey("input_symbols_main_bottom")
    val SYMBOLS_SYM = stringPreferencesKey("input_symbols_sym")
    val SYMBOLS_SYM_2 = stringPreferencesKey("input_symbols_sym_2")
    val SYMBOLS_SYM_3 = stringPreferencesKey("input_symbols_sym_3")
    val SYMBOLS_SYM_4 = stringPreferencesKey("input_symbols_sym_4")

    /** Recently used emoji, most recent first (unit-separator delimited). */
    val RECENT_EMOJI = stringPreferencesKey("recent_emoji")

    /** Keyboard panel transparency, 0.2f..1f. */
    val KEYBOARD_OPACITY = floatPreferencesKey("keyboard_opacity")

    /** Key caption typeface id, see [com.alphabitlabs.termboard.domain.model.KeyboardFont]. */
    val KEYBOARD_FONT = stringPreferencesKey("keyboard_font")

    /** Serialised user-defined layouts, see CustomLayoutCodec. */
    val CUSTOM_LAYOUTS = stringPreferencesKey("custom_layouts")

    /** Serialised macros, see MacroCodec. */
    val MACROS = stringPreferencesKey("macros")

    /** Id of the user-defined layout currently used for the letters layer. */
    val ACTIVE_CUSTOM_LAYOUT = stringPreferencesKey("active_custom_layout")

    // --- in-keyboard AI agent -------------------------------------------------
    val AGENT_ENABLED = booleanPreferencesKey("agent_enabled")
    val AGENT_BASE_URL = stringPreferencesKey("agent_base_url")
    val AGENT_API_KEY = stringPreferencesKey("agent_api_key")
    val AGENT_MODEL = stringPreferencesKey("agent_model")
    val AGENT_TEMPERATURE = floatPreferencesKey("agent_temperature")
    val AGENT_SYSTEM_PROMPT = stringPreferencesKey("agent_system_prompt")
    val AGENT_TOOLS_ENABLED = booleanPreferencesKey("agent_tools_enabled")
    val AGENT_VISION_ENABLED = booleanPreferencesKey("agent_vision_enabled")
    val AGENT_AUTO_APPROVE = booleanPreferencesKey("agent_auto_approve")
    val AGENT_PRESET = stringPreferencesKey("agent_preset")
}
