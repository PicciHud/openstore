package com.looker.droidify.ui.selfUpdate

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.View.MeasureSpec
import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.R
import com.looker.droidify.databinding.SelfUpdatePageBinding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
class SelfUpdatePageLayoutTest {
    @Test
    fun `progress leaves the button in place below long scrollable notes`() {
        checkLayout(320, 480)
        checkLayout(640, 240)
    }

    private fun checkLayout(widthDp: Int, heightDp: Int) {
        val context = ContextThemeWrapper(
            ApplicationProvider.getApplicationContext<Context>(),
            R.style.Theme_Main_Light,
        )
        val density = context.resources.displayMetrics.density
        val width = (widthDp * density).roundToInt()
        val height = (heightDp * density).roundToInt()
        val page = SelfUpdatePageBinding.inflate(LayoutInflater.from(context))
        fun layoutPage() {
            page.root.measure(
                MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY),
            )
            page.root.layout(0, 0, width, height)
        }

        page.releaseNotes.text.text = "Release notes\n".repeat(100)
        layoutPage()
        val buttonTop = page.downloadButton.top
        assertTrue(page.releaseScroll.canScrollVertically(1))
        page.releaseScroll.scrollTo(0, page.releaseScroll.getChildAt(0).height)
        page.downloadStatus.text = context.getString(R.string.self_update_downloading)
        page.downloadStatus.visibility = View.VISIBLE
        page.downloadProgress.visibility = View.VISIBLE
        page.downloadButton.isEnabled = false
        layoutPage()

        assertTrue(page.releaseScroll.height > 0)
        assertTrue(page.releaseScroll.bottom <= page.downloadStatus.top)
        assertTrue(page.downloadProgress.height > 0)
        assertTrue(page.downloadProgress.bottom <= page.downloadButton.top)
        assertEquals(buttonTop, page.downloadButton.top)
        assertTrue(page.downloadButton.height > 0)
        assertTrue(page.downloadButton.bottom <= height - page.root.paddingBottom)
    }
}
