package com.alphabitlabs.termboard.domain.model

enum class KeyboardLayoutType(val id: Int, val displayName: String) {
    QWERTY(0, "QWERTY"),
    AZERTY(1, "AZERTY"),
    DVORAK(2, "Dvorak"),
    QWERTZ(3, "QWERTZ"),
    COLEMAK(4, "Colemak DH"),
    WORKMAN(5, "Workman");

    companion object {
        fun fromId(id: Int): KeyboardLayoutType = entries.firstOrNull { it.id == id } ?: QWERTY
    }
}

enum class KeyboardLayer { NORMAL, SYMBOL, CLIPBOARD, NUMERIC, EMOJI }

enum class ThemeMode { SYSTEM, LIGHT, DARK, CUSTOM }

data class ModifierState(
    val shift: Boolean = false,
    val shiftLock: Boolean = false,
    val ctrl: Boolean = false,
    val ctrlLock: Boolean = false,
) {
    fun consumeShift(): ModifierState =
        if (shiftLock) this else copy(shift = false)

    fun consumeCtrl(): ModifierState =
        if (ctrlLock) this else copy(ctrl = false)
}
