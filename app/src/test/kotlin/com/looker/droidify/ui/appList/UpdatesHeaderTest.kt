package com.looker.droidify.ui.appList

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.View.MeasureSpec
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Height of the header of the Updates list. */
@RunWith(RobolectricTestRunner::class)
class UpdatesHeaderTest {

    private val adapter = UpdatesHeaderAdapter(onSignerMismatchesClick = {})

    @Test
    fun `without updates it takes one pixel, so the empty state does not scroll`() {
        // Never 0: RecyclerFastScroller divides by the height of the first row.
        adapter.summary = 0 to 0L
        assertEquals(1, headerHeight())
    }

    @Test
    fun `with updates it has the height of its content`() {
        adapter.summary = 2 to 1_000_000L
        assertTrue(headerHeight() > 1)
    }

    private fun headerHeight(): Int {
        val context = ContextThemeWrapper(
            ApplicationProvider.getApplicationContext<Context>(),
            R.style.Theme_Main_Light,
        )
        val holder = adapter.onCreateViewHolder(FrameLayout(context), 0)
        adapter.onBindViewHolder(holder, 0)
        holder.itemView.measure(
            MeasureSpec.makeMeasureSpec(1080, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
        )
        return holder.itemView.measuredHeight
    }
}
