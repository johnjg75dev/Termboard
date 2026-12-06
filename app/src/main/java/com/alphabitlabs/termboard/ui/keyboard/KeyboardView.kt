package com.alphabitlabs.termboard.ui.keyboard

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alphabitlabs.termboard.domain.model.KeyActionType
import com.alphabitlabs.termboard.domain.model.KeyDefinition
import com.alphabitlabs.termboard.domain.model.KeyboardLayer
import com.alphabitlabs.termboard.domain.model.KeyboardTheme
import com.alphabitlabs.termboard.domain.model.KeyboardUiState
import com.alphabitlabs.termboard.layout.KeyCode
import kotlinx.coroutines.delay

/**
 * The whole keyboard: weighted key rows inside a themed panel.
 * Height, font size, typeface and opacity come from [KeyboardUiState].
 *
 * Features that live here rather than in the IME:
 *  - long-press "alternates" strip (accents, quotes, extra symbols)
 *  - horizontal swipe cycles the layout ring ([onCycleLayout])
 *  - trackpad keys of custom layouts are rendered inline
 */
@Composable
fun KeyboardView(
    state: KeyboardUiState,
    onKey: (KeyDefinition) -> Unit,
    onLongPress: (KeyDefinition) -> Unit,
    onLongPressOption: (String) -> Unit,
    modifier: Modifier = Modifier,
    heightOverride: androidx.compose.ui.unit.Dp? = null,
    onCycleLayout: (Int) -> Unit = {},
) {
    // Opacity only fades the panel and key backgrounds; captions stay legible.
    val theme = state.theme.withOpacity(state.opacity)
    val fontFamily = state.font.fontFamily()
    var alternates by remember { mutableStateOf<Pair<KeyDefinition, List<String>>?>(null) }
    // Switching layers must never leave a stale accents strip behind.
    LaunchedEffect(state.layer, state.customLayout?.id) { alternates = null }
    val configuration = LocalConfiguration.current
    val landscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val percent = if (landscape) state.heightPercentLandscape else state.heightPercentPortrait
    val heightDp = heightOverride ?: (configuration.screenHeightDp.toFloat() *
        (percent.coerceIn(20, 75) / 100f))
        .coerceAtLeast(170f)
        .dp

    val density = LocalDensity.current
    val swipeThreshold = with(density) { 64.dp.toPx() }
    // Keeps the gesture coroutine alive across recompositions (a function
    // reference is a new object every time, which would restart the drag).
    val cycleLayout by rememberUpdatedState(onCycleLayout)

    val layoutName = state.customLayout?.name?.ifBlank { "Custom layout" } ?: state.layoutType.displayName
    var layoutFlash by remember { mutableStateOf(false) }
    var firstLayout by remember { mutableStateOf(true) }
    LaunchedEffect(layoutName) {
        if (firstLayout) {
            firstLayout = false
            return@LaunchedEffect
        }
        layoutFlash = true
        delay(900)
        layoutFlash = false
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp)
            .background(theme.background)
            // Swiping across the keyboard cycles layouts. Horizontal drags are
            // only claimed here (the keys use tap gestures), so the trackpad and
            // the keys keep working while vertical scrolling in the panel does not
            // get stolen.
            .pointerInput(state.layer) {
                var travelled = 0f
                detectHorizontalDragGestures(
                    onDragStart = { travelled = 0f },
                    onDragEnd = {
                        if (travelled <= -swipeThreshold) cycleLayout(1)
                        else if (travelled >= swipeThreshold) cycleLayout(-1)
                    },
                    onDragCancel = { travelled = 0f },
                    onHorizontalDrag = { _, dragAmount -> travelled += dragAmount },
                )
            },
    ) {
        Row(Modifier.fillMaxSize()) {
            // One-handed mode biases the panel to the right for thumb reach.
            if (state.oneHanded) Spacer(Modifier.weight(0.18f))
            Column(
                modifier = Modifier
                    .weight(if (state.oneHanded) 0.82f else 1f)
                    .fillMaxHeight()
                    .padding(horizontal = 3.dp, vertical = 3.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (alternates != null) {
                    AlternatesStrip(
                        active = alternates,
                        theme = theme,
                        fontSizeSp = state.fontSizeSp,
                        fontFamily = fontFamily,
                        modifier = Modifier.fillMaxWidth().weight(0.8f),
                        onPick = { text ->
                            onLongPressOption(text)
                            alternates = null
                        },
                        onDismiss = { alternates = null },
                    )
                }

                state.rows.forEachIndexed { index, row ->
                    val rowWeight = if (index == 0) 0.9f else 1f
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(rowWeight),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        row.forEach { key ->
                            if (key.action?.type == KeyActionType.TOUCHPAD) {
                                TouchpadKey(
                                    key = key,
                                    theme = theme,
                                    fontFamily = fontFamily,
                                    fontSizeSp = state.fontSizeSp,
                                    modifier = Modifier.weight(key.weight),
                                    onMove = { code -> onKey(KeyDefinition(code = code)) },
                                    onTap = { onKey(KeyDefinition(code = KeyCode.ENTER)) },
                                )
                            } else {
                                KeyView(
                                    key = key,
                                    theme = theme,
                                    shiftActive = state.modifiers.shift,
                                    ctrlActive = state.modifiers.ctrl,
                                    borders = state.borders,
                                    fontSizeSp = state.fontSizeSp,
                                    preview = state.preview,
                                    fontFamily = fontFamily,
                                    modifier = Modifier.weight(key.weight),
                                    onPress = { onKey(key) },
                                    onLongPress = {
                                        if (key.longPressOptions.isNotEmpty()) {
                                            alternates = key to key.longPressOptions
                                        } else {
                                            onLongPress(key)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                if (state.layer == KeyboardLayer.EMOJI) {
                    HintText(
                        text = "Tap an emoji to insert · long-press \u263A for the clipboard and snippets",
                        theme = theme,
                        fontFamily = fontFamily,
                    )
                }

                if (state.layer == KeyboardLayer.CLIPBOARD) {
                    HintText(
                        text = "Tap the clipboard or a snippet to insert · hold SYM for the number pad",
                        theme = theme,
                        fontFamily = fontFamily,
                    )
                }
            }
        }

        // Brief label naming the layout the user swiped to, so switching layouts
        // is discoverable. It never consumes touches.
        if (layoutFlash) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = layoutName,
                    color = theme.accent,
                    fontSize = 14.sp,
                    fontFamily = fontFamily,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(theme.background.copy(alpha = 0.85f))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun HintText(
    text: String,
    theme: KeyboardTheme,
    fontFamily: androidx.compose.ui.text.font.FontFamily,
) {
    Text(
        text = text,
        color = theme.foreground.copy(alpha = 0.55f),
        fontSize = 10.sp,
        fontFamily = fontFamily,
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun AlternatesStrip(
    active: Pair<KeyDefinition, List<String>>?,
    theme: KeyboardTheme,
    fontSizeSp: Float,
    fontFamily: androidx.compose.ui.text.font.FontFamily,
    modifier: Modifier = Modifier,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val current = active ?: return
    val key = current.first
    val options = current.second
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(theme.background.copy(alpha = 0.98f))
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = key.label.ifEmpty { "alt" } + " ›",
            color = theme.accent,
            fontSize = (fontSizeSp - 4).coerceAtLeast(9f).sp,
            fontFamily = fontFamily,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
        options.forEach { option ->
            val label = option.replace("\n", "⏎").replace("\t", "⇥")
            Text(
                text = label,
                color = theme.foreground,
                fontSize = (fontSizeSp - 1).sp,
                fontFamily = fontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(theme.keyBackground)
                    .clickable { onPick(option) }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .semantics { contentDescription = "Insert $label" },
            )
        }
        Text(
            text = "✕",
            color = theme.foreground.copy(alpha = 0.6f),
            fontSize = 12.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable { onDismiss() }
                .padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

internal fun KeyDefinition.isRepeatableKey(): Boolean =
    isRepeatable || code == KeyCode.DELETE ||
        code == KeyCode.ARROW_LEFT || code == KeyCode.ARROW_RIGHT ||
        code == KeyCode.ARROW_UP || code == KeyCode.ARROW_DOWN

internal fun KeyDefinition.a11yLabel(): String =
    contentDescription ?: label.ifEmpty { icon?.name?.lowercase()?.replace('_', ' ') ?: "key" }
