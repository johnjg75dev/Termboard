package com.alphabitlabs.termboard.ui.keyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alphabitlabs.termboard.domain.model.KeyDefinition
import com.alphabitlabs.termboard.domain.model.KeyboardTheme
import com.alphabitlabs.termboard.layout.KeyCode

/**
 * A touchpad area inside the keyboard.
 *
 * Dragging converts finger movement into arrow-key presses (cursor movement in
 * the editor / terminal), tapping sends Enter, and nothing here ever produces
 * text. Movement is accumulated so that small jitters do not spam the connection:
 * one key press per [STEP_DP] of travel.
 */
@Composable
fun TouchpadKey(
    key: KeyDefinition,
    theme: KeyboardTheme,
    fontFamily: FontFamily,
    fontSizeSp: Float,
    modifier: Modifier = Modifier,
    onMove: (Int) -> Unit,
    onTap: () -> Unit,
) {
    var active by remember { mutableStateOf(false) }
    val move by rememberUpdatedState(onMove)
    val tap by rememberUpdatedState(onTap)
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(2.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) blend(theme.keyBackground, theme.accent) else theme.keyBackground)
            .pointerInput(Unit) {
                val step = STEP_DP.dp.toPx()
                var accX = 0f
                var accY = 0f
                detectDragGestures(
                    onDragStart = {
                        accX = 0f
                        accY = 0f
                        active = true
                    },
                    onDragEnd = { active = false },
                    onDragCancel = { active = false },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        accX += dragAmount.x
                        accY += dragAmount.y
                        while (accX >= step) {
                            accX -= step
                            move(KeyCode.ARROW_RIGHT)
                        }
                        while (accX <= -step) {
                            accX += step
                            move(KeyCode.ARROW_LEFT)
                        }
                        while (accY >= step) {
                            accY -= step
                            move(KeyCode.ARROW_DOWN)
                        }
                        while (accY <= -step) {
                            accY += step
                            move(KeyCode.ARROW_UP)
                        }
                    },
                )
            }
            .pointerInput(Unit) { detectTapGestures { tap() } },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = key.label.ifBlank { "◈ TRACKPAD" },
            color = theme.foreground.copy(alpha = 0.8f),
            fontSize = (fontSizeSp - 5).coerceAtLeast(8f).sp,
            fontFamily = fontFamily,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

/** Finger travel that produces one arrow key press. */
private const val STEP_DP = 22f
