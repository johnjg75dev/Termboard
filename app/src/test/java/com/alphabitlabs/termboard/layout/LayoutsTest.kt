package com.alphabitlabs.termboard.layout

import com.alphabitlabs.termboard.domain.model.KeyboardLayoutType
import com.alphabitlabs.termboard.domain.model.KeyboardTheme
import com.alphabitlabs.termboard.domain.model.Snippet
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LayoutsTest {

    @Test
    fun `top row always starts with Esc and ends with SYM`() {
        val row = Layouts.topRow(topRowActions = false)
        assertThat(row.first().code).isEqualTo(KeyCode.ESCAPE)
        assertThat(row.last().code).isEqualTo(KeyCode.SYM)
    }

    @Test
    fun `top row swaps arrows for clipboard actions`() {
        val arrows = Layouts.topRow(false).map { it.code }
        val actions = Layouts.topRow(true).map { it.code }
        assertThat(arrows).contains(KeyCode.ARROW_LEFT)
        assertThat(actions).contains(KeyCode.SELECT_ALL)
        assertThat(actions).doesNotContain(KeyCode.ARROW_LEFT)
    }

    @Test
    fun `qwerty layout has three letter rows plus custom top and bottom`() {
        val rows = Layouts.normalLayout(KeyboardLayoutType.QWERTY, "`1234567890-=", "", "\\?,")
        assertThat(rows).hasSize(5)
        assertThat(rows[1].map { it.label })
            .containsExactly("q", "w", "e", "r", "t", "y", "u", "i", "o", "p").inOrder()
    }

    @Test
    fun `every layout contains shift and backspace`() {
        KeyboardLayoutType.entries.forEach { type ->
            val rows = Layouts.normalLayout(type, "", "", "\\?,")
            val codes = rows.flatten().map { it.code }
            assertThat(codes).contains(KeyCode.SHIFT)
            assertThat(codes).contains(KeyCode.DELETE)
        }
    }

    @Test
    fun `symbol layout falls back to function rows when extra rows are empty`() {
        val rows = Layouts.symbolLayout("~!@#", "\\|/", "", "", "\\?,")
        val labels = rows.flatten().map { it.label }
        assertThat(labels).contains("F1")
        assertThat(labels).contains("F12")
        assertThat(labels).contains("Home")
    }

    @Test
    fun `clipboard layout shows clipboard text and every snippet`() {
        val snippets = listOf(
            Snippet(id = 1, title = "printf", body = "printf(\"\");"),
            Snippet(id = 2, title = "loop", body = "for(;;){}"),
        )
        val rows = Layouts.clipboardLayout("copied text", snippets)
        val texts = rows.flatten().mapNotNull { it.outputText }
        assertThat(texts).contains("copied text")
        assertThat(texts).contains("printf(\"\");")
        assertThat(texts).contains("for(;;){}")
    }

    @Test
    fun `empty clipboard shows placeholder`() {
        val rows = Layouts.clipboardLayout(null, emptyList())
        assertThat(rows.flatten().map { it.label }).contains("Nothing copied")
    }

    @Test
    fun `numeric layout has digits zero through nine`() {
        val labels = Layouts.numericLayout().flatten().map { it.label }
        (0..9).forEach { assertThat(labels).contains(it.toString()) }
    }

    @Test
    fun `all theme presets have unique ids`() {
        val ids = KeyboardTheme.presets.map { it.id }
        assertThat(ids).containsNoDuplicates()
    }
}
