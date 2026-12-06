package com.alphabitlabs.termboard.domain.model

import androidx.compose.ui.graphics.Color

/**
 * Immutable keyboard theme. Replaces the old Java ThemeInfo/UiTheme pair.
 * Colors are stored as ARGB Long so they survive DataStore + Room.
 */
data class KeyboardTheme(
    val id: String,
    val name: String,
    val background: Color,
    val keyBackground: Color,
    val foreground: Color,
    val accent: Color,
    val isDark: Boolean,
) {
    /**
     * Same theme with the panel and key colours scaled towards transparent.
     *
     * Only the backgrounds are affected: captions stay fully opaque so a
     * translucent keyboard is still readable over whatever is behind it.
     */
    fun withOpacity(opacity: Float): KeyboardTheme {
        val alpha = opacity.coerceIn(MIN_OPACITY, 1f)
        if (alpha >= 1f) return this
        return copy(
            background = background.copy(alpha = background.alpha * alpha),
            keyBackground = keyBackground.copy(alpha = keyBackground.alpha * alpha),
        )
    }

    companion object {
        /** Below this the keyboard is too faint to use. */
        const val MIN_OPACITY = 0.2f

        val MaterialDark = KeyboardTheme(
            id = "material_dark",
            name = "Material Dark",
            background = Color(0xFF263238),
            keyBackground = Color(0xFF37474F),
            foreground = Color.White,
            accent = Color(0xFF80CBC4),
            isDark = true,
        )
        val MaterialLight = KeyboardTheme(
            id = "material_light",
            name = "Material Light",
            background = Color(0xFFECEFF1),
            keyBackground = Color.White,
            foreground = Color.Black,
            accent = Color(0xFF00897B),
            isDark = false,
        )
        val PureBlack = KeyboardTheme(
            id = "pure_black",
            name = "Pure Black (AMOLED)",
            background = Color.Black,
            keyBackground = Color(0xFF212121),
            foreground = Color.White,
            accent = Color(0xFF80CBC4),
            isDark = true,
        )
        val White = KeyboardTheme(
            id = "white",
            name = "White",
            background = Color.White,
            keyBackground = Color(0xFFF5F5F5),
            foreground = Color.Black,
            accent = Color(0xFF3F51B5),
            isDark = false,
        )
        val Blue = KeyboardTheme(
            id = "blue",
            name = "Blue",
            background = Color(0xFF0D47A1),
            keyBackground = Color(0xFF1565C0),
            foreground = Color.White,
            accent = Color(0xFF90CAF9),
            isDark = true,
        )
        val Purple = KeyboardTheme(
            id = "purple",
            name = "Purple",
            background = Color(0xFF4A148C),
            keyBackground = Color(0xFF6A1B9A),
            foreground = Color.White,
            accent = Color(0xFFCE93D8),
            isDark = true,
        )
        val Dracula = KeyboardTheme(
            id = "dracula",
            name = "Dracula",
            background = Color(0xFF282A36),
            keyBackground = Color(0xFF44475A),
            foreground = Color(0xFFF8F8F2),
            accent = Color(0xFFBD93F9),
            isDark = true,
        )
        val Solarized = KeyboardTheme(
            id = "solarized",
            name = "Solarized Dark",
            background = Color(0xFF002B36),
            keyBackground = Color(0xFF073642),
            foreground = Color(0xFF93A1A1),
            accent = Color(0xFFB58900),
            isDark = true,
        )
        val Monokai = KeyboardTheme(
            id = "monokai",
            name = "Monokai",
            background = Color(0xFF272822),
            keyBackground = Color(0xFF3E3D32),
            foreground = Color(0xFFF8F8F2),
            accent = Color(0xFFA6E22E),
            isDark = true,
        )

        val presets: List<KeyboardTheme> = listOf(
            MaterialDark, MaterialLight, PureBlack, White, Blue, Purple, Dracula, Solarized, Monokai
        )

        fun byId(id: String): KeyboardTheme =
            presets.firstOrNull { it.id == id } ?: MaterialDark

        fun custom(background: Long, foreground: Long): KeyboardTheme = KeyboardTheme(
            id = "custom",
            name = "Custom",
            background = Color(background),
            keyBackground = Color(background).copy(alpha = 0.9f),
            foreground = Color(foreground),
            accent = Color(foreground),
            isDark = true,
        )
    }
}
