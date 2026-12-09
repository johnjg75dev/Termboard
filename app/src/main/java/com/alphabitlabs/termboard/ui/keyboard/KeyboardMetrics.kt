package com.alphabitlabs.termboard.ui.keyboard

import android.content.res.Configuration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.alphabitlabs.termboard.domain.model.KeyboardUiState

/**
 * Height calculation for the keyboard panel.
 *
 * Shared by [KeyboardView] and the IME's split layout: when the AI panel is open
 * the panel and the keyboard have to agree on a height, so the formula lives in
 * one place instead of being duplicated (and drifting) in two.
 */
object KeyboardMetrics {

    /** Floor so the keyboard never collapses into an unusable strip. */
    const val MIN_HEIGHT_DP = 170f

    /** Fraction of the screen the keyboard may use when the AI panel shares it. */
    const val PANEL_KEYBOARD_FRACTION = 0.45f

    fun heightDp(
        state: KeyboardUiState,
        configuration: Configuration,
        override: Dp? = null,
    ): Dp {
        if (override != null) return override
        val landscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val percent = if (landscape) state.heightPercentLandscape else state.heightPercentPortrait
        val computed = configuration.screenHeightDp.toFloat() * (percent.coerceIn(20, 75) / 100f)
        return computed.coerceAtLeast(MIN_HEIGHT_DP).dp
    }

    /**
     * Height of the chat panel when it sits above the keys (portrait).
     *
     * Clamped so the panel plus the keyboard still fit inside the display: the
     * IME window cannot be taller than the screen, and a clipped composer is
     * worse than a short transcript.
     */
    fun panelHeightDp(configuration: Configuration, keyboardHeight: Dp): Dp {
        val total = configuration.screenHeightDp.toFloat()
        val room = (total - keyboardHeight.value - 48f).coerceAtLeast(120f)
        val wanted = (total * 0.34f).coerceIn(180f, 340f)
        return wanted.coerceAtMost(room).dp
    }

    /** Height both halves get in the landscape split. */
    fun splitHeightDp(configuration: Configuration): Dp {
        val computed = configuration.screenHeightDp.toFloat() * PANEL_KEYBOARD_FRACTION
        return computed.coerceAtLeast(MIN_HEIGHT_DP).dp
    }
}
