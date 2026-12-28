package com.looker.droidify.ui.tabsFragment

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.R
import com.looker.droidify.databinding.FloatingSearchBinding
import com.looker.droidify.ui.appList.ListHeaderAdapter
import com.looker.droidify.ui.appList.UpdatesHeaderAdapter
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FloatingSearchTest {
    @Test
    fun `opening an empty panel hides the catalog and closing restores the same pager`() {
        val context = ContextThemeWrapper(
            ApplicationProvider.getApplicationContext<Context>(),
            R.style.Theme_Main_Light,
        )
        val parent = FrameLayout(context)
        val panel = FloatingSearchBinding.inflate(LayoutInflater.from(context), parent, true)
        val pager = View(context)
        panel.catalogPages.addView(pager)
        val margins = panel.root.layoutParams as ViewGroup.MarginLayoutParams

        panel.showPanel(true)
        assertEquals(View.VISIBLE, panel.searchHeader.visibility)
        assertEquals(View.INVISIBLE, panel.catalogPages.visibility)
        assertFalse(panel.toolbarSearch.isIconified)
        assertEquals(context.getString(R.string.search_apps), panel.toolbarSearch.queryHint.toString())
        assertTrue(margins.leftMargin > 0)
        assertEquals(margins.leftMargin, margins.rightMargin)
        assertTrue(panel.root.clipToOutline)

        panel.showPanel(false)
        assertEquals(View.GONE, panel.searchHeader.visibility)
        assertEquals(View.VISIBLE, panel.catalogPages.visibility)
        assertSame(pager, panel.catalogPages.getChildAt(0))
        assertEquals(0, margins.leftMargin)
        assertFalse(panel.root.clipToOutline)
    }

    @Test
    fun `catalog headings stay out of results even during a refresh`() = runTest {
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
        val catalog = ListHeaderAdapter(this, owner.lifecycle, {}, {}, "Order")
        val updates = UpdatesHeaderAdapter {}
        catalog.searching = true
        updates.searching = true
        catalog.apps = emptyList()
        updates.summary = 1 to 100L
        assertEquals(0, catalog.itemCount)
        assertEquals(0, updates.itemCount)

        catalog.searching = false
        updates.searching = false
        assertEquals(1, catalog.itemCount)
        assertEquals(1, updates.itemCount)
    }
}
