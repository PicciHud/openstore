package com.looker.droidify.ui.appList

import android.content.Context
import android.view.View
import android.view.View.MeasureSpec
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UpdatesLayoutManagerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val barSpace = 72
    private val manager = UpdatesLayoutManager(context) { barSpace }

    private fun updates(vararg heights: Int): RecyclerView {
        val list = RecyclerView(context)
        list.setPadding(0, 10, 0, 20)
        list.layoutManager = manager
        list.adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            override fun getItemCount() = heights.size

            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
                object : RecyclerView.ViewHolder(View(parent.context)) {}

            override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                holder.itemView.layoutParams = RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, heights[position] - 4,
                ).apply { bottomMargin = 4 }
            }
        }
        list.measure(
            MeasureSpec.makeMeasureSpec(320, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(470, MeasureSpec.EXACTLY),
        )
        list.layout(0, 0, 320, 470)
        return list
    }

    @Test
    fun `one pixel of overflow keeps the bar visible`() {
        val list = updates(32, 130, 130, 149)
        list.scrollBy(0, 1)
        assertFalse(manager.canHideBar())
    }

    @Test
    fun `exact fit without the bar keeps it visible even past the header`() {
        val list = updates(32, 160, 160, 160)
        list.scrollBy(0, 1)
        assertFalse(manager.canHideBar())
        list.scrollBy(0, 100)
        assertTrue(manager.findLastCompletelyVisibleItemPosition() == 3)
        assertFalse(manager.canHideBar())
    }

    @Test
    fun `taller rows allow hiding with the same app count`() {
        val list = updates(32, 160, 160, 161)
        list.scrollBy(0, 1)
        assertTrue(manager.canHideBar())
    }

    @Test
    fun `long lists allow hiding away from both ends`() {
        val list = updates(32, 300, 300, 300, 300)
        list.scrollBy(0, 400)
        assertTrue(manager.canHideBar())
    }
}
