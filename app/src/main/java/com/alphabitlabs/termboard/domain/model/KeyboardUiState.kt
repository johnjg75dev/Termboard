package com.alphabitlabs.termboard.domain.model

/** User-defined code snippet (replaces the 7 hard-coded "pins"). */
data class Snippet(
    val id: Long = 0,
    val title: String,
    val body: String,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

/** Everything the keyboard needs to render, as one immutable snapshot. */
data class KeyboardUiState(
    val layer: KeyboardLayer = KeyboardLayer.NORMAL,
    val layoutType: KeyboardLayoutType = KeyboardLayoutType.QWERTY,
    val theme: KeyboardTheme = KeyboardTheme.MaterialDark,
    val modifiers: ModifierState = ModifierState(),
    val rows: List<List<KeyDefinition>> = emptyList(),
    val clipboardText: String? = null,
    val snippets: List<Snippet> = emptyList(),
    /** Last emoji used, most recent first — shown above the emoji grid. */
    val recentEmoji: List<String> = emptyList(),
    val preview: Boolean = false,
    val borders: Boolean = true,
    val sound: Boolean = false,
    val vibrate: Boolean = true,
    val vibrateMs: Int = 1,
    val autoPairBrackets: Boolean = true,
    val heightPercentPortrait: Int = 40,
    val heightPercentLandscape: Int = 70,
    val fontSizeSp: Float = 18f,
    val oneHanded: Boolean = false,
    /** 0.2f..1f — transparency of the keyboard panel and keys. */
    val opacity: Float = 1f,
    val font: KeyboardFont = KeyboardFont.MONOSPACE,
    /** Active user-defined layout for the letters layer, if any. */
    val customLayout: CustomLayout? = null,
    val customLayouts: List<CustomLayout> = emptyList(),
    val macros: List<Macro> = emptyList(),
    /** The in-keyboard AI panel is configured and may be opened. */
    val agentEnabled: Boolean = false,
    /** The AI panel is currently sharing the IME window with the keys. */
    val agentPanelOpen: Boolean = false,
) {
    val isShiftActive: Boolean get() = modifiers.shift
    val isCtrlActive: Boolean get() = modifiers.ctrl
}
