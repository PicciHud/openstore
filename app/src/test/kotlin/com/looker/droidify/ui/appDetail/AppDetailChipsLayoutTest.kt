package com.looker.droidify.ui.appDetail

import android.content.Context
import android.graphics.Rect
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.View.MeasureSpec
import android.widget.HorizontalScrollView
import androidx.test.core.app.ApplicationProvider
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.looker.droidify.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppDetailChipsLayoutTest {
    private val context = ContextThemeWrapper(
        ApplicationProvider.getApplicationContext<Context>(),
        R.style.Theme_Main_Light,
    )
    private val header = LayoutInflater.from(context).inflate(R.layout.app_detail_header, null)
    private val scroll = requireNotNull(
        header.findViewById<HorizontalScrollView>(R.id.app_chips_scroll),
    )
    private val chips = requireNotNull(scroll.findViewById<ChipGroup>(R.id.app_chips))
    private val unbounded = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)

    @Test
    fun `resizing centers a fitting row and keeps both ends reachable on a narrow screen`() {
        scroll.layoutDirection = View.LAYOUT_DIRECTION_LTR
        val width = measureChips()
        resize(width + 100)
        assertEquals(50, bounds().left)
        assertEquals(scroll.width - 50, bounds().right)

        resize(width / 2)
        assertEquals(width, chips.width)
        assertEquals(0, bounds().left)
        scroll.scrollTo(width, 0)
        assertEquals(scroll.width, bounds().right)

        resize(width + 100)
        assertEquals(50, bounds().left)
    }

    @Test
    fun `large chips in RTL start at the right and scroll to the left edge`() {
        scroll.layoutDirection = View.LAYOUT_DIRECTION_RTL
        val width = measureChips(textSizeSp = 28f)
        resize(width / 2)
        assertEquals(width, chips.width)
        assertEquals(scroll.width, bounds().right)
        scroll.scrollTo(0, 0)
        assertEquals(0, bounds().left)
    }

    private fun measureChips(textSizeSp: Float = 14f): Int {
        for (label in listOf("1.2.3", "F-Droid", "GPL-3.0")) {
            chips.addView(
                Chip(context).apply {
                    text = label
                    textSize = textSizeSp
                    setEnsureMinTouchTargetSize(false)
                },
            )
        }
        scroll.measure(unbounded, unbounded)
        return chips.measuredWidth
    }

    private fun resize(width: Int) {
        scroll.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), unbounded)
        scroll.layout(0, 0, width, scroll.measuredHeight)
    }

    private fun bounds() = Rect().apply {
        chips.getDrawingRect(this)
        scroll.offsetDescendantRectToMyCoords(chips, this)
        offset(-scroll.scrollX, 0)
    }
}
