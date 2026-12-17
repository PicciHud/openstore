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
 * layout pass. Android can drop a layout request made then, so the arrow must not need one.
 */
@RunWith(RobolectricTestRunner::class)
class ScrollToTopLayoutTest {

    @Test
    fun `the hidden arrow has its place already and needs no layout to appear`() {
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

        val arrow = root.findViewById<View>(R.id.scroll_to_top)
        assertEquals("hidden at first", View.INVISIBLE, arrow.visibility)
        assertTrue("has a size while hidden", arrow.width > 0 && arrow.height > 0)

        arrow.visibility = View.VISIBLE
        assertFalse("needs a layout to appear", arrow.isLayoutRequested)
    }

    private companion object {
        const val WIDTH = 1080
        const val HEIGHT = 1920
    }
}
