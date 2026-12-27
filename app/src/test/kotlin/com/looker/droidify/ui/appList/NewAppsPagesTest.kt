package com.looker.droidify.ui.appList

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The automatic advance walks the pages of the apps and never reaches the arrow. */
class NewAppsPagesTest {
    @Test
    fun `the first page is opaque behind the last by mid transition`() {
        assertEquals(0, wrapIncomingAlpha(0f))
        assertEquals(255, wrapOutgoingAlpha(0f))
        assertTrue(wrapIncomingAlpha(0.25f) in 1..254)
        assertTrue(wrapOutgoingAlpha(0.25f) in 1..254)
        assertEquals(255, wrapIncomingAlpha(0.5f))
        assertTrue(wrapOutgoingAlpha(0.5f) in 1..254)
        assertEquals(255, wrapIncomingAlpha(1f))
        assertEquals(0, wrapOutgoingAlpha(1f))
    }

    @Test
    fun `a page follows the one before and the last one returns to the first`() {
        val appPages = 5
        assertEquals(1, nextAppPage(0, appPages))
        assertEquals(3, nextAppPage(2, appPages))
        assertEquals(4, nextAppPage(3, appPages))
        assertEquals(0, nextAppPage(4, appPages))
    }

    @Test
    fun `a single page of apps stays where it is`() {
        assertEquals(0, nextAppPage(0, 1))
        assertEquals(0, nextAppPage(0, 0))
    }

    @Test
    fun `a page outside the apps is brought back to the cycle`() {
        // The arrow is not a page of the apps: an index past the end wraps from the last app.
        assertEquals(0, nextAppPage(5, 5))
        assertEquals(1, nextAppPage(-1, 5))
    }

    @Test
    fun `the arrow column is not counted as a page of apps`() {
        // Ten apps: five pairs and the column of the arrow.
        assertEquals(5, appPageCount(columns = 6, hasEndPage = true))
        // Nine apps: five columns, the last one holds a single app above the arrow.
        assertEquals(5, appPageCount(columns = 5, hasEndPage = false))
        assertEquals(1, appPageCount(columns = 2, hasEndPage = true))
    }

    @Test
    fun `the continuous position does not jump when the nearest page changes`() {
        val epsilon = 0.0001f
        // LTR: the two nearest pages describe the same position with opposite distances.
        assertEquals(2.25f, railScrollPosition(2, -250, 1000, rtl = false, pageCount = 5), epsilon)
        assertEquals(2.25f, railScrollPosition(3, 750, 1000, rtl = false, pageCount = 5), epsilon)
        // RTL starts at the right edge, so the distances have the opposite sign.
        assertEquals(2.25f, railScrollPosition(2, 250, 1000, rtl = true, pageCount = 5), epsilon)
        assertEquals(2.25f, railScrollPosition(3, -750, 1000, rtl = true, pageCount = 5), epsilon)
    }

    @Test
    fun `the continuous position stays inside the available pages`() {
        val epsilon = 0.0001f
        assertEquals(0f, railScrollPosition(0, 500, 1000, rtl = false, pageCount = 5), epsilon)
        assertEquals(4f, railScrollPosition(4, -500, 1000, rtl = false, pageCount = 5), epsilon)
        assertEquals(2f, railScrollPosition(2, 500, 0, rtl = false, pageCount = 5), epsilon)
        assertEquals(0f, railScrollPosition(0, 0, 1000, rtl = false, pageCount = 0), epsilon)
    }

    @Test
    fun `an automatic turn lasts 900 ms per page and scales with distance`() {
        assertEquals(900, railAutoScrollDuration(distance = 1000, stride = 1000))
        assertEquals(450, railAutoScrollDuration(distance = 500, stride = 1000))
        assertEquals(1800, railAutoScrollDuration(distance = 2000, stride = 1000))
        assertEquals(0, railAutoScrollDuration(distance = 0, stride = 1000))
        assertEquals(0, railAutoScrollDuration(distance = 1000, stride = 0))
    }

    @Test
    fun `only the cycle wrap uses a reset instead of animating backward`() {
        assertTrue(isRailCycleReset(page = 4, target = 0))
        assertFalse(isRailCycleReset(page = 3, target = 4))
        assertFalse(isRailCycleReset(page = 0, target = 1))
    }
}
