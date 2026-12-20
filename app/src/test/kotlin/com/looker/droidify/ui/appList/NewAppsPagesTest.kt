package com.looker.droidify.ui.appList

import org.junit.Assert.assertEquals
import org.junit.Test

/** The automatic advance walks the pages of the apps and never reaches the arrow. */
class NewAppsPagesTest {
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
}
