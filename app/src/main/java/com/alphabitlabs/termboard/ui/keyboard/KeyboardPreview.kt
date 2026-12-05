package com.alphabitlabs.termboard.ui.keyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.alphabitlabs.termboard.domain.model.KeyboardTheme
import com.alphabitlabs.termboard.domain.model.KeyboardUiState
import com.alphabitlabs.termboard.domain.model.ModifierState
import com.alphabitlabs.termboard.layout.Layouts

/**
 * Quick static preview of a full keyboard snapshot for Android Studio,
 * used to eyeball themes without deploying to a device.
 */
@Preview(showBackground = true, widthDp = 400, heightDp = 300)
@Composable
fun KeyboardPreviewDark() = KeyboardSnapshot(KeyboardTheme.MaterialDark)

@Preview(showBackground = true, widthDp = 400, heightDp = 300)
@Composable
fun KeyboardPreviewLight() = KeyboardSnapshot(KeyboardTheme.MaterialLight)

@Preview(showBackground = true, widthDp = 400, heightDp = 300)
@Composable
fun KeyboardPreviewDracula() = KeyboardSnapshot(KeyboardTheme.Dracula)

@Composable
private fun KeyboardSnapshot(theme: KeyboardTheme) {
    val state = KeyboardUiState(
        theme = theme,
        modifiers = ModifierState(),
        rows = listOf(Layouts.topRow(false)) +
            Layouts.normalLayout(
                com.alphabitlabs.termboard.domain.model.KeyboardLayoutType.QWERTY,
                "`1234567890-=",
                "",
                "\\?,",
            ),
        heightPercentPortrait = 45,
    )
    Box(
        Modifier
            .fillMaxWidth()
            .height(280.dp)
            .padding(4.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(theme.background),
    ) {
        KeyboardView(
            state = state,
            onKey = {},
            onLongPress = {},
            onLongPressOption = {},
            heightOverride = 272.dp,
        )
    }
}
