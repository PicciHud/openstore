package com.looker.droidify.ui.tabsFragment

import android.content.Context
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
class NewAppsBackPreviewTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val page = View(context).apply { layout(0, 0, 1000, 600) }
    private val pager = View(context).apply { visibility = View.INVISIBLE }
    private val container = FrameLayout(context).apply {
        addView(page)
        addView(pager)
    }
    private var closes = 0
    private val preview = NewAppsBackPreview(pager, { page.takeIf { it.parent != null } }) {
        closes++
        container.removeView(page)
        true
    }

    @Test
    fun `a cancelled gesture restores New apps above the hidden pager`() {
        preview.start(0f)
        preview.progressed(0.5f)
        assertEquals(View.VISIBLE, pager.visibility)
        assertEquals(page, container.getChildAt(1))
        assertEquals(-200f, page.translationX, 0.001f)
        preview.cancel()
        shadowOf(Looper.getMainLooper()).idleFor(500, TimeUnit.MILLISECONDS)
        assertEquals(View.INVISIBLE, pager.visibility)
        assertEquals(0f, page.translationX, 0f)
        assertEquals(1f, page.scaleX, 0f)
        assertEquals(1f, page.scaleY, 0f)
        assertEquals(0, closes)
    }

    @Test
    fun `committing from the right closes once and keeps Explore visible`() {
        preview.start(999f)
        preview.progressed(0.5f)
        assertEquals(200f, page.translationX, 0.001f)
        assertTrue(preview.commit())
        assertFalse(preview.commit())
        assertEquals(1, closes)
        assertEquals(View.VISIBLE, pager.visibility)
    }

    @Test
    fun `ordinary Back and interrupted previews leave navigation to the caller`() {
        assertFalse(preview.commit())
        preview.start(0f)
        preview.progressed(0.5f)
        preview.reset()
        preview.progressed(0.9f)
        assertFalse(preview.commit())
        assertEquals(View.INVISIBLE, pager.visibility)
        assertEquals(0f, page.translationX, 0f)
        assertEquals(0, closes)
    }
}
