package com.looker.droidify.ui.appList

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.View.MeasureSpec
import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ExpandingDotsIndicatorTest {
    @Test
    fun `wrap transfers the pill directly to the first app without lighting the arrow`() {
        for (progress in listOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
            val weights = (0..5).map { wrapDotExpansion(4, progress, it) }
            assertEquals(progress, weights[0], 0.0001f)
            assertEquals(1f - progress, weights[4], 0.0001f)
            assertEquals(0f, weights[5], 0.0001f)
            assertEquals(1f, weights.sum(), 0.0001f)
        }
    }

    @Test
    fun `the outgoing and incoming dots share one continuous expansion`() {
        val epsilon = 0.0001f
        assertEquals(1f, dotExpansion(2f, 2), epsilon)
        assertEquals(0f, dotExpansion(2f, 1), epsilon)
        assertEquals(0.5f, dotExpansion(2.5f, 2), epsilon)
        assertEquals(0.5f, dotExpansion(2.5f, 3), epsilon)
        assertEquals(0f, dotExpansion(2.5f, 1), epsilon)
        val totalWeight = (0..4).sumOf { dotExpansion(2.5f, it).toDouble() }
        assertEquals(1.0, totalWeight, 0.0001)
    }

    @Test
    fun `following the scroll redraws without another layout or a width change`() {
        val context = ContextThemeWrapper(
            ApplicationProvider.getApplicationContext<Context>(),
            R.style.Theme_Main_Light,
        )
        val dots = ExpandingDotsIndicator(context, null)
        dots.setPageCount(5)
        val unspecified = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        dots.measure(unspecified, unspecified)
        dots.layout(0, 0, dots.measuredWidth, dots.measuredHeight)
        val restingWidth = dots.measuredWidth
        assertTrue(restingWidth > 0)

        dots.setScrollPosition(2.5f)

        assertEquals(2.5f, dots.scrollPosition, 0.0001f)
        assertFalse("a scroll frame must not request layout", dots.isLayoutRequested)
        dots.measure(unspecified, unspecified)
        assertEquals("the expanded pill needs no extra width", restingWidth, dots.measuredWidth)
    }
}
