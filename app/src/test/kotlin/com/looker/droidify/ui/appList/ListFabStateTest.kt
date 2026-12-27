package com.looker.droidify.ui.appList

import org.junit.Assert.assertEquals
import org.junit.Test

/** Visibility and resting positions shared by Explore, Installed and the full New apps list. */
class ListFabStateTest {
    @Test
    fun `expanded toolbar search hides both controls regardless of scrolling or results`() {
        for (requested in listOf(false, true)) {
            for (atTop in listOf(false, true)) {
                for (hasApps in listOf(false, true)) {
                    assertEquals(
                        ListFabState(searchVisible = false, arrowVisible = false),
                        listFabState(
                            enabled = true,
                            searchRequested = requested,
                            atTop = atTop,
                            hasApps = hasApps,
                            searchExpanded = true,
                        ),
                    )
                }
            }
        }
    }


    @Test
    fun `at the top only search is visible`() {
        assertEquals(
            ListFabState(searchVisible = true, arrowVisible = false),
            listFabState(enabled = true, searchRequested = true, atTop = true, hasApps = true),
        )
    }

    @Test
    fun `scrolling down swaps search for the arrow`() {
        assertEquals(
            ListFabState(searchVisible = false, arrowVisible = true),
            listFabState(enabled = true, searchRequested = false, atTop = false, hasApps = true),
        )
    }

    @Test
    fun `scrolling up away from the top keeps both controls visible`() {
        assertEquals(
            ListFabState(searchVisible = true, arrowVisible = true),
            listFabState(enabled = true, searchRequested = true, atTop = false, hasApps = true),
        )
    }

    @Test
    fun `a disabled list shows neither control`() {
        assertEquals(
            ListFabState(searchVisible = false, arrowVisible = false),
            listFabState(enabled = false, searchRequested = true, atTop = false, hasApps = true),
        )
    }

    @Test
    fun `an empty list restores search and hides the arrow`() {
        assertEquals(
            ListFabState(searchVisible = true, arrowVisible = false),
            listFabState(enabled = true, searchRequested = false, atTop = false, hasApps = false),
        )
    }

    @Test
    fun `the arrow rests above search or in the same bottom slot`() {
        assertEquals(-64f, arrowTranslationY(searchVisible = true, searchHeight = 56, gap = 8), 0f)
        assertEquals(0f, arrowTranslationY(searchVisible = false, searchHeight = 56, gap = 8), 0f)
    }
}
