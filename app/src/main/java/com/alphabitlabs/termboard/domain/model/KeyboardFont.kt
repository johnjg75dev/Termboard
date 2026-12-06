package com.alphabitlabs.termboard.domain.model

/** Typeface choices offered for key captions. */
enum class KeyboardFont(val id: String, val label: String) {
    MONOSPACE("monospace", "Monospace"),
    SANS_SERIF("sans", "Sans serif"),
    SERIF("serif", "Serif"),
    CURSIVE("cursive", "Cursive"),
    SYSTEM("system", "System default");

    companion object {
        fun fromId(id: String): KeyboardFont = entries.firstOrNull { it.id == id } ?: MONOSPACE
    }
}
