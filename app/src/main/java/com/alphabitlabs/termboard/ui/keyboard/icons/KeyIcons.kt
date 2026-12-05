package com.alphabitlabs.termboard.ui.keyboard.icons

import androidx.annotation.DrawableRes
import com.alphabitlabs.termboard.R
import com.alphabitlabs.termboard.domain.model.KeyIcon

/**
 * Maps abstract [KeyIcon]s to the vector drawables carried over from the
 * original app. Icons without an asset (shift, ctrl, sym) fall back to text.
 */
@DrawableRes
fun KeyIcon.drawableRes(): Int? = when (this) {
    KeyIcon.BACKSPACE -> R.drawable.ic_backspace_24dp
    KeyIcon.ENTER -> R.drawable.ic_keyboard_return_24dp
    KeyIcon.SPACE -> R.drawable.ic_space_bar_24dp
    KeyIcon.ARROW_LEFT -> R.drawable.ic_keyboard_arrow_left_24dp
    KeyIcon.ARROW_RIGHT -> R.drawable.ic_keyboard_arrow_right_24dp
    KeyIcon.ARROW_UP -> R.drawable.ic_keyboard_arrow_up_24dp
    KeyIcon.ARROW_DOWN -> R.drawable.ic_keyboard_arrow_down_24dp
    KeyIcon.SELECT_ALL -> R.drawable.ic_select_all_24dp
    KeyIcon.CUT -> R.drawable.ic_cut_24dp
    KeyIcon.COPY -> R.drawable.ic_copy_24dp
    KeyIcon.PASTE -> R.drawable.ic_paste_24dp
    KeyIcon.UNDO -> R.drawable.ic_undo_24dp
    KeyIcon.REDO -> R.drawable.ic_redo_24dp
    KeyIcon.SHIFT, KeyIcon.CTRL, KeyIcon.SYM, KeyIcon.CLIPBOARD,
    KeyIcon.ESCAPE, KeyIcon.TAB -> null
}
