package com.alphabitlabs.termboard.domain.model

/** Full settings snapshot — one flow instead of 20 for the UI layer. */
data class KeyboardSettings(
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
)
