package com.looker.droidify.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FastScrollerGeometryTest {
    private val geometry = fastScrollGeometry(
        viewportHeight = 1000,
        itemCount = 100,
        visibleItems = 10,
        minThumbHeight = 48,
    )!!

    @Test
    fun `the thumb height uses items and viewport once`() {
        assertEquals(100, geometry.itemCount)
        assertEquals(10, geometry.visibleItems)
        assertEquals(100, geometry.rowHeight)
        assertEquals(100, geometry.thumbHeight)
    }

    @Test
    fun `the minimum thumb height never exceeds the viewport`() {
        assertEquals(48, fastScrollGeometry(1000, 1000, 10, 48)!!.thumbHeight)
        assertEquals(40, fastScrollGeometry(40, 1000, 10, 48)!!.thumbHeight)
    }

    @Test
    fun `the handle is hidden unless apps overflow the viewport`() {
        assertEquals(909, fastScrollGeometry(1000, 11, 10, 48)!!.thumbHeight)
        assertNull(fastScrollGeometry(1000, 10, 10, 48))
        assertNull(fastScrollGeometry(1000, 9, 10, 48))
        assertNull(fastScrollGeometry(1000, 100, 0, 48))
        assertNull(fastScrollGeometry(0, 100, 10, 48))
        assertTrue(canFastScroll(hasApps = true, itemCount = 11, visibleItems = 10))
        assertFalse(canFastScroll(hasApps = true, itemCount = 10, visibleItems = 10))
        assertFalse(canFastScroll(hasApps = false, itemCount = 100, visibleItems = 10))
    }

    @Test
    fun `the scroll fraction uses adapter items instead of uniform pixel rows`() {
        assertEquals(0.25f, scrollFraction(22.5f, geometry), 0.0001f)
        assertEquals(0f, scrollFraction(-1f, geometry), 0.0001f)
        assertEquals(1f, scrollFraction(200f, geometry), 0.0001f)
    }

    @Test
    fun `a drag maps to an adapter position and an offset inside that row`() {
        assertEquals(FastScrollTarget(67, -50), scrollTarget(0.75f, geometry))
        assertEquals(FastScrollTarget(22, -50), scrollTarget(0.25f, geometry))
        assertEquals(FastScrollTarget(0, 0), scrollTarget(0f, geometry))
        assertEquals(FastScrollTarget(90, 0), scrollTarget(1f, geometry))
    }

    @Test
    fun `the pressed width interpolates without changing its endpoints`() {
        assertEquals(8, interpolatedThumbWidth(8, 12, 0f))
        assertEquals(10, interpolatedThumbWidth(8, 12, 0.5f))
        assertEquals(12, interpolatedThumbWidth(8, 12, 1f))
        assertEquals(8, interpolatedThumbWidth(8, 12, -1f))
        assertEquals(12, interpolatedThumbWidth(8, 12, 2f))
    }
}
