package com.alphabitlabs.termboard.layout

import com.alphabitlabs.termboard.domain.model.CustomKey
import com.alphabitlabs.termboard.domain.model.CustomLayout
import com.alphabitlabs.termboard.domain.model.KeyAction
import com.alphabitlabs.termboard.domain.model.KeyActionType
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CustomLayoutBuilderTest {

    @Test
    fun `rows and weights are mapped one to one`() {
        val layout = CustomLayout(
            id = "l",
            name = "L",
            rows = listOf(
                listOf(CustomKey("a", 2f, KeyAction.text("a")), CustomKey("b", 1f, KeyAction.text("b"))),
                listOf(CustomKey("c", 1f, KeyAction.text("c"))),
            ),
        )
        val rows = CustomLayoutBuilder.build(layout)
        assertThat(rows).hasSize(2)
        assertThat(rows[0]).hasSize(2)
        assertThat(rows[0][0].weight).isEqualTo(2f)
    }

    @Test
    fun `text actions become outputText`() {
        val key = CustomLayoutBuilder.build(
            CustomLayout("l", "L", listOf(listOf(CustomKey("hi", 1f, KeyAction.text("hello"))))),
        )[0][0]
        assertThat(key.outputText).isEqualTo("hello")
        assertThat(key.action?.type).isEqualTo(KeyActionType.TEXT)
    }

    @Test
    fun `caption falls back to the action label`() {
        val key = CustomLayoutBuilder.build(
            CustomLayout("l", "L", listOf(listOf(CustomKey("", 1f, KeyAction(KeyActionType.TOUCHPAD))))),
        )[0][0]
        assertThat(key.label).isEqualTo("Trackpad")
    }

    @Test
    fun `empty rows are dropped`() {
        val rows = CustomLayoutBuilder.build(
            CustomLayout("l", "L", listOf(emptyList(), listOf(CustomKey.text("a", "a")))),
        )
        assertThat(rows).hasSize(1)
    }

    @Test
    fun `unassigned keys carry no action`() {
        val key = CustomLayoutBuilder.build(CustomLayout("l", "L", listOf(listOf(CustomKey("x")))))[0][0]
        assertThat(key.action).isNull()
        assertThat(key.longPressAction).isNull()
    }

    @Test
    fun `weights are clamped to the supported range`() {
        val tiny = CustomLayoutBuilder.build(
            CustomLayout("l", "L", listOf(listOf(CustomKey("x", 0.01f, KeyAction.text("x"))))),
        )[0][0]
        val huge = CustomLayoutBuilder.build(
            CustomLayout("l", "L", listOf(listOf(CustomKey("x", 99f, KeyAction.text("x"))))),
        )[0][0]
        assertThat(tiny.weight).isEqualTo(CustomLayout.MIN_WEIGHT)
        assertThat(huge.weight).isEqualTo(CustomLayout.MAX_WEIGHT)
    }

    @Test
    fun `special key captions are available for the editor`() {
        assertThat(CustomLayoutBuilder.captionFor(KeyCode.ARROW_LEFT)).isEqualTo("←")
        assertThat(CustomLayoutBuilder.captionFor(KeyCode.ENTER)).isEqualTo("Enter")
        assertThat(CustomLayoutBuilder.specialKeys.map { it.first }).contains(KeyCode.TAB)
    }

    @Test
    fun `starter layout contains a trackpad and is switched on by id`() {
        val starter = CustomLayout.create("Starter")
        assertThat(starter.rows.flatten().any { it.action.type == KeyActionType.TOUCHPAD }).isTrue()
        assertThat(starter.id).isNotEmpty()
        assertThat(CustomLayout.create("Other").id).isNotEqualTo(starter.id)
    }
}
