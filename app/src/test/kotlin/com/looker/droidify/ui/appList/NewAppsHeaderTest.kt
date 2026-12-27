package com.looker.droidify.ui.appList

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.View.MeasureSpec
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.R
import com.looker.droidify.databinding.NewAppsHeaderBinding
import com.looker.droidify.model.ProductFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class NewAppsHeaderTest {
    @Test
    @Config(qualifiers = "it-w320dp")
    fun `Italian sort labels reserve the same space on a narrow screen`() {
        assertStableSortSize()
    }

    @Test
    @Config(qualifiers = "en-w320dp")
    fun `English sort labels reserve the same space on a narrow screen`() {
        assertStableSortSize()
    }

    private fun assertStableSortSize() {
        val context = ContextThemeWrapper(
            ApplicationProvider.getApplicationContext<Context>(),
            R.style.Theme_Main_Light,
        )
        val rows = NewAppsAdapter(toggleOrder = {}, open = {})
        val selection = NewAppsSelection(ProductFilter(), "", oldest = false)
        rows.submitList(listOf(NewAppsRow.Header(10, selection)))
        val list = RecyclerView(context).apply { layoutManager = LinearLayoutManager(context) }
        val holder = rows.createViewHolder(list, rows.getItemViewType(0))
        rows.bindViewHolder(holder, 0)
        val header = NewAppsHeaderBinding.bind(holder.itemView)
        val width = (320 * context.resources.displayMetrics.density).toInt()
        fun measureLabel(label: Int): Pair<Int, Int> {
            header.sortOrder.setText(label)
            header.root.measure(
                MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
            )
            return header.sortOrder.measuredWidth to header.sortOrder.measuredHeight
        }
        val newest = measureLabel(R.string.new_apps_newest)
        assertTrue(newest.first > 0 && newest.second > 0)
        assertEquals(newest, measureLabel(R.string.new_apps_oldest))
        assertEquals(newest, measureLabel(R.string.new_apps_newest))
    }

    @Test
    @Config(qualifiers = "it")
    fun `Italian filtered count and sort button match the current selection`() {
        val context = ContextThemeWrapper(
            ApplicationProvider.getApplicationContext<Context>(),
            R.style.Theme_Main_Light,
        )
        val list = RecyclerView(context).apply { layoutManager = LinearLayoutManager(context) }
        var toggled = false
        val rows = NewAppsAdapter(toggleOrder = { toggled = true }, open = {})
        val selection = NewAppsSelection(ProductFilter(repositoryId = 1), "", oldest = true)
        rows.submitList(listOf(NewAppsRow.Header(2, selection)))
        val holder = rows.createViewHolder(list, rows.getItemViewType(0))
        rows.bindViewHolder(holder, 0)
        val header = NewAppsHeaderBinding.bind(holder.itemView)
        assertEquals("2 app · Filtrate", header.count.text.toString())
        assertEquals(context.getString(R.string.new_apps_oldest), header.sortOrder.text.toString())
        header.sortOrder.performClick()
        assertTrue(toggled)
    }
}
