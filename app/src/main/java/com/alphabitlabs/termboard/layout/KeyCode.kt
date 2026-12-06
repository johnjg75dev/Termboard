package com.alphabitlabs.termboard.layout

/**
 * Special (non-character) key codes. Kept compatible with the original
 * Java implementation so existing layouts / tests keep working.
 */
object KeyCode {
    const val ESCAPE = -2
    const val SYM = -1
    const val ENTER = -4
    const val DELETE = -5
    const val F1 = -6
    const val F2 = -7
    const val F3 = -8
    const val F4 = -9
    const val F5 = -10
    const val F6 = -11
    const val F7 = -12
    const val F8 = -13
    const val F9 = -14
    const val F10 = -15
    const val F11 = -16
    const val F12 = -17
    const val HOME = -18
    const val END = -19
    const val INSERT = -20
    const val FORWARD_DELETE = -21
    const val PAGE_UP = -22
    const val PAGE_DOWN = -23

    /** Opens the emoji layer (tap) / clipboard layer (long-press). */
    const val EMOJI = -24

    /** Returns from the emoji layer to the letters. */
    const val ALPHA = -25

    /** Re-reads the system clipboard while the clipboard layer is open. */
    const val REFRESH_CLIPBOARD = -26

    /** Opens or closes the in-keyboard AI panel (long-press opens its settings). */
    const val AGENT = -27

    const val SHIFT = 16
    const val CTRL = 17
    const val SPACE = 32
    const val TAB = 9

    const val ARROW_LEFT = 5000
    const val ARROW_DOWN = 5001
    const val ARROW_UP = 5002
    const val ARROW_RIGHT = 5003

    const val SELECT_ALL = 53737
    const val CUT = 53738
    const val COPY = 53739
    const val PASTE = 53740
    const val UNDO = 53741
    const val REDO = 53742
}
