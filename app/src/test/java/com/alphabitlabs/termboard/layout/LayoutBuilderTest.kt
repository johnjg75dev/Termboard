package com.alphabitlabs.termboard.layout

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LayoutBuilderTest {

    @Test
    fun `rows keep their order and widths`() {
        val rows = LayoutBuilder().apply {
            row { key('a'); key('b', weight = 2f) }
            row { spaceKey(weight = 5f) }
        }.build()
        assertThat(rows).hasSize(2)
        assertThat(rows[0].map { it.label }).containsExactly("a", "b").inOrder()
        assertThat(rows[0][1].weight).isEqualTo(2f)
        assertThat(rows[1][0].weight).isEqualTo(5f)
    }

    @Test
    fun `empty rows are dropped`() {
        val rows = LayoutBuilder().apply {
            row { }
            row { key('x') }
        }.build()
        assertThat(rows).hasSize(1)
    }

    @Test
    fun `letter keys carry shift labels`() {
        val rows = LayoutBuilder().apply { row { key('q') } }.build()
        assertThat(rows[0][0].onShiftLabel).isEqualTo("Q")
    }

    @Test
    fun `long press map offers accents for vowels`() {
        assertThat(LongPressMap.forChar('e')).contains("é")
        assertThat(LongPressMap.forChar('E')).contains("é")
        assertThat(LongPressMap.forChar('z')).isEmpty()
    }

    @Test
    fun `letters map to their char codes`() {
        val rows = LayoutBuilder().apply { row { key('k') } }.build()
        assertThat(rows[0][0].code).isEqualTo('k'.code)
    }
}
