package com.alphabitlabs.termboard.ui.keyboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alphabitlabs.termboard.domain.model.KeyDefinition
import com.alphabitlabs.termboard.domain.model.KeyboardTheme
import com.alphabitlabs.termboard.layout.KeyCode
import com.alphabitlabs.termboard.ui.keyboard.icons.drawableRes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * One keyboard key: icon or monospace label, pressed highlight,
 * auto-repeat for backspace/arrows, long-press alternates and an
 * optional floating preview of the character.
 *
 * New vs. the old canvas view:
 *  - auto-repeat while holding backspace or an arrow
 *  - long-press opens the alternates strip and suppresses the tap
 *  - taps fire on release, so a long press never types the base character
 */
@Composable
fun KeyView(
    key: KeyDefinition,
    theme: KeyboardTheme,
    shiftActive: Boolean,
    ctrlActive: Boolean,
    borders: Boolean,
    fontSizeSp: Float,
    preview: Boolean = false,
    fontFamily: FontFamily = FontFamily.Monospace,
    modifier: Modifier = Modifier,
    onPress: () -> Unit,
    onLongPress: () -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val repeat = key.isRepeatableKey()
    val hasAlternates = key.longPressOptions.isNotEmpty()

    val isModifierKey = key.code == KeyCode.SHIFT || key.code == KeyCode.CTRL
    val active = (key.code == KeyCode.SHIFT && shiftActive) ||
        (key.code == KeyCode.CTRL && ctrlActive)
    val baseColor = if (active) theme.accent else theme.keyBackground
    val contentColor = if (active) theme.background else theme.foreground
    val description = key.a11yLabel()

    Box(modifier = modifier.fillMaxSize()) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(2.dp)
                .semantics { contentDescription = description }
                .pointerInput(key.code, repeat, hasAlternates) {
                    if (repeat) {
                        detectTapGestures(
                            onPress = {
                                pressed = true
                                view.performHapticFeedback(
                                    android.view.HapticFeedbackConstants.KEYBOARD_TAP,
                                )
                                onPress()
                                val ticker = scope.launch {
                                    delay(REPEAT_DELAY_MS)
                                    while (true) {
                                        onPress()
                                        delay(REPEAT_INTERVAL_MS)
                                    }
                                }
                                tryAwaitRelease()
                                ticker.cancel()
                                pressed = false
                            },
                        )
                    } else {
                        var longPressed = false
                        detectTapGestures(
                            onPress = {
                                longPressed = false
                                pressed = true
                                val released = tryAwaitRelease()
                                pressed = false
                                if (released && !longPressed) onPress()
                            },
                            onLongPress = {
                                longPressed = true
                                pressed = false
                                view.performHapticFeedback(
                                    android.view.HapticFeedbackConstants.LONG_PRESS,
                                )
                                onLongPress()
                            },
                        )
                    }
                },
            shape = RoundedCornerShape(6.dp),
            color = if (pressed) blend(baseColor, theme.accent) else baseColor,
            border = if (borders) {
                BorderStroke(1.dp, theme.background.copy(alpha = 0.9f))
            } else {
                null
            },
            tonalElevation = 0.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                val iconRes = key.icon?.drawableRes()
                if (iconRes != null) {
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = description,
                        tint = contentColor,
                        modifier = Modifier.fillMaxSize(fraction = 0.55f),
                    )
                } else {
                    Text(
                        text = labelFor(key, shiftActive),
                        color = contentColor,
                        fontSize = fontSizeSp.sp,
                        fontFamily = fontFamily,
                        fontWeight = if (isModifierKey) FontWeight.SemiBold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 3.dp),
                    )
                }
            }
        }

        if (pressed && preview && key.icon == null && key.label.length <= 3) {
            // Popup preview of the character, like the original app's key popup.
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = theme.keyBackground,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-34).dp),
            ) {
                Text(
                    text = labelFor(key, shiftActive),
                    color = theme.foreground,
                    fontSize = (fontSizeSp + 6).sp,
                    fontFamily = fontFamily,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }
    }
}

private const val REPEAT_DELAY_MS = 400L
private const val REPEAT_INTERVAL_MS = 60L

private fun labelFor(key: KeyDefinition, shiftActive: Boolean): String {
    if (shiftActive && key.onShiftLabel != null && key.label.length == 1) return key.onShiftLabel
    return key.displayLabel
}

internal fun blend(base: Color, overlay: Color, overlayAlpha: Float = 0.3f): Color = Color(
    red = base.red * (1 - overlayAlpha) + overlay.red * overlayAlpha,
    green = base.green * (1 - overlayAlpha) + overlay.green * overlayAlpha,
    blue = base.blue * (1 - overlayAlpha) + overlay.blue * overlayAlpha,
    // Keep the base alpha so a translucent keyboard (opacity setting) stays
    // translucent while a key is held down.
    alpha = base.alpha,
)
