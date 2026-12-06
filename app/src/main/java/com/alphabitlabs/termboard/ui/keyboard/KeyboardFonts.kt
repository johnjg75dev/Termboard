package com.alphabitlabs.termboard.ui.keyboard

import androidx.compose.ui.text.font.FontFamily
import com.alphabitlabs.termboard.domain.model.KeyboardFont

/** Maps the persisted font choice to a Compose [FontFamily]. */
fun KeyboardFont.fontFamily(): FontFamily = when (this) {
    KeyboardFont.MONOSPACE -> FontFamily.Monospace
    KeyboardFont.SANS_SERIF -> FontFamily.SansSerif
    KeyboardFont.SERIF -> FontFamily.Serif
    KeyboardFont.CURSIVE -> FontFamily.Cursive
    KeyboardFont.SYSTEM -> FontFamily.Default
}
