package com.looker.droidify.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class PagePopMotionTest {

    @Test
    fun `the page slides two fifths of its width toward the side the gesture began`() {
        assertEquals(0f, PagePopMotion.translationX(1000, 0f, fromLeft = true), 0f)
        assertEquals(-400f, PagePopMotion.translationX(1000, 1f, fromLeft = true), 0f)
        assertEquals(400f, PagePopMotion.translationX(1000, 1f, fromLeft = false), 0f)
        assertEquals(-200f, PagePopMotion.translationX(1000, 0.5f, fromLeft = true), 0f)
    }

    @Test
    fun `an out-of-range progress is clamped to the gesture`() {
        assertEquals(-400f, PagePopMotion.translationX(1000, 2f, fromLeft = true), 0f)
        assertEquals(0f, PagePopMotion.translationX(1000, -1f, fromLeft = true), 0f)
    }

    @Test
    fun `the page shrinks slightly and never grows`() {
        assertEquals(1f, PagePopMotion.scale(0f), 0f)
        assertEquals(0.95f, PagePopMotion.scale(0.5f), 0.000001f)
        assertEquals(0.90f, PagePopMotion.scale(1f), 0f)
        assertEquals(1f, PagePopMotion.scale(-1f), 0f)
        assertEquals(0.90f, PagePopMotion.scale(2f), 0f)
    }
}
