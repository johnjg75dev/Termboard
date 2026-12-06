package com.alphabitlabs.termboard.ui.keyboard

import com.alphabitlabs.termboard.domain.model.KeyDefinition
import com.alphabitlabs.termboard.domain.model.ModifierState

/** One-shot actions the IME has to perform on the InputConnection. */
sealed interface KeyboardEvent {
    data class KeyPressed(val key: KeyDefinition, val modifiers: ModifierState) : KeyboardEvent
    data class CommitText(val text: String) : KeyboardEvent
    data object HideKeyboard : KeyboardEvent
    data object ShowImePicker : KeyboardEvent

    /** Long-press on the AI key: open the agent settings screen. */
    data object OpenAgentSettings : KeyboardEvent
}
