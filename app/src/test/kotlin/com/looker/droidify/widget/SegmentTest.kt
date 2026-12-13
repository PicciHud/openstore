package com.looker.droidify.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class SegmentTest {

    @Test
    fun `a single row is rounded on both ends`() {
        assertEquals(Segment.SINGLE, Segment.of(0, 1))
    }

    @Test
    fun `rows of a group get first, middle and last`() {
        assertEquals(
            listOf(Segment.FIRST, Segment.MIDDLE, Segment.MIDDLE, Segment.LAST),
            (0 until 4).map { Segment.of(it, 4) },
        )
        assertEquals(listOf(Segment.FIRST, Segment.LAST), (0 until 2).map { Segment.of(it, 2) })
    }

    @Test
    fun `only the ends of the group are rounded`() {
        assertEquals(true to true, Segment.SINGLE.roundTop to Segment.SINGLE.roundBottom)
        assertEquals(true to false, Segment.FIRST.roundTop to Segment.FIRST.roundBottom)
        assertEquals(false to false, Segment.MIDDLE.roundTop to Segment.MIDDLE.roundBottom)
        assertEquals(false to true, Segment.LAST.roundTop to Segment.LAST.roundBottom)
    }
}
