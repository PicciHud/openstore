package com.looker.droidify.widget

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The fast scrolling moves the list only for a drag that begins on the handle. */
class FastScrollerHandleTest {
    private val width = 1080
    private val trackWidth = 48
    private val thumbHeight = 300
    private val thumbTop = 400

    private fun starts(x: Float, y: Float, rtl: Boolean = false) =
        startsOnHandle(x, y, width, trackWidth, thumbHeight, thumbTop, rtl)

    @Test
    fun `a drag on the handle starts the fast scrolling`() {
        assertTrue(starts(1070f, 500f))
        assertTrue(starts(1070f, thumbTop.toFloat()))
        assertTrue(starts(1070f, (thumbTop + thumbHeight).toFloat()))
    }

    @Test
    fun `a touch on the edge away from the handle is left to the list`() {
        assertFalse(starts(1070f, 100f))
        assertFalse(starts(1070f, (thumbTop + thumbHeight + 1).toFloat()))
    }

    @Test
    fun `a touch on the content is never a fast scroll`() {
        assertFalse(starts(540f, 500f))
        assertFalse(starts(0f, 500f))
    }

    @Test
    fun `in a right to left layout the handle is on the left`() {
        assertTrue(starts(10f, 500f, rtl = true))
        assertFalse(starts(1070f, 500f, rtl = true))
    }
}
