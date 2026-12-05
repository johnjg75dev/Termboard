package com.alphabitlabs.termboard.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.alphabitlabs.termboard.domain.model.KeyboardTheme

private val Teal = Color(0xFF00897B)
private val TealLight = Color(0xFF4EBAAA)
private val Slate = Color(0xFF263238)
private val SlateLight = Color(0xFF37474F)

private val DarkScheme = darkColorScheme(
    primary = TealLight,
    onPrimary = Color(0xFF00251F),
    primaryContainer = Color(0xFF005045),
    secondary = Color(0xFF80CBC4),
    background = Color(0xFF12181A),
    surface = Color(0xFF1A2225),
    surfaceVariant = Color(0xFF263238),
    onBackground = Color(0xFFE3E7E8),
    onSurface = Color(0xFFE3E7E8),
)

private val LightScheme = lightColorScheme(
    primary = Teal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB2DFDB),
    secondary = Slate,
    background = Color(0xFFF7F9F9),
    surface = Color.White,
    surfaceVariant = Color(0xFFECEFF1),
    onBackground = Slate,
    onSurface = Slate,
)

/** Material 3 app theme (settings screens). */
@Composable
fun TermboardTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        typography = MaterialTheme.typography,
        content = content,
    )
}

/** Maps a keyboard theme to Material colors for the settings preview. */
fun KeyboardTheme.previewSurface(): Color = keyBackground
fun KeyboardTheme.previewContent(): Color = foreground
