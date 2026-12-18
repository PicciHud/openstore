package com.looker.droidify.ui.appList

import android.content.Context
import android.view.ContextThemeWrapper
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
