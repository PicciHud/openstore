package com.looker.droidify.ui.appList

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When the bottom bar hides. */
class HidesNavigationTest {

    @Test
    fun `hides while scrolling down among the apps`() {
        assertTrue(hidesNavigation(scrollingDown = true, atTop = false, hasApps = true))
    }

    @Test
    fun `stays while scrolling up and at the top`() {
        assertFalse(hidesNavigation(scrollingDown = false, atTop = false, hasApps = true))
        assertFalse(hidesNavigation(scrollingDown = true, atTop = true, hasApps = true))
    }

    @Test
    fun `stays in a list without apps`() {
        assertFalse(hidesNavigation(scrollingDown = true, atTop = false, hasApps = false))
    }
}
