package com.looker.droidify.ui.appList

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.View.MeasureSpec
import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * After a rotation the list restores its position, and shows the scroll-to-top arrow, during a
 * layout pass. Android can drop a layout request made then, so neither button may need one.
 */
@RunWith(RobolectricTestRunner::class)
class ScrollToTopLayoutTest {

    @Test
    fun `hidden controls keep the same slot and need no layout to change visibility`() {
        val context = ContextThemeWrapper(
            ApplicationProvider.getApplicationContext<Context>(),
            R.style.Theme_Main_Light,
        )
        val root = LayoutInflater.from(context).inflate(R.layout.recycler_view_with_fab, null)
        root.measure(
            MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
        )
        root.layout(0, 0, WIDTH, HEIGHT)

        val search = root.findViewById<View>(R.id.search_fab)
        val arrow = root.findViewById<View>(R.id.scroll_to_top)
        assertEquals("hidden at first", View.INVISIBLE, arrow.visibility)
        assertTrue("arrow has a size while hidden", arrow.width > 0 && arrow.height > 0)
        assertEquals("same bottom slot", search.bottom, arrow.bottom)
        assertEquals("same end slot", search.right, arrow.right)

        arrow.visibility = View.VISIBLE
        search.visibility = View.INVISIBLE
        assertFalse("arrow needs no layout to appear", arrow.isLayoutRequested)
        assertFalse("search needs no layout to disappear", search.isLayoutRequested)
        assertTrue("search keeps its size while hidden", search.width > 0 && search.height > 0)
    }

    private companion object {
        const val WIDTH = 1080
        const val HEIGHT = 1920
    }
}
