package com.looker.droidify.ui.appList

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.FrameLayout
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.R
import com.looker.droidify.databinding.ExploreHeaderBinding
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ListHeaderAdapterTest {
    @Test
    fun `only a saved position with the header offscreen defers the header bind`() {
        assertFalse(shouldDeferHeaderBindForRestore(hasSavedState = false, firstVisiblePosition = 1))
        assertFalse(shouldDeferHeaderBindForRestore(hasSavedState = true, firstVisiblePosition = 0))
        assertFalse(
            shouldDeferHeaderBindForRestore(
                hasSavedState = true,
                firstVisiblePosition = RecyclerView.NO_POSITION,
            ),
        )
        assertTrue(shouldDeferHeaderBindForRestore(hasSavedState = true, firstVisiblePosition = 1))
    }

    @Test
    fun `a deferred empty result is bound after the position is restored`() = runTest {
        val context = ContextThemeWrapper(
            ApplicationProvider.getApplicationContext<Context>(),
            R.style.Theme_Main_Light,
        )
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
        val adapter = ListHeaderAdapter(this, owner.lifecycle, {}, {}, "Order", {})
        val holder = adapter.onCreateViewHolder(FrameLayout(context), R.layout.list_header)
        val header = ExploreHeaderBinding.bind(holder.itemView)
        adapter.apps = emptyList()
        adapter.deferAppsUntilRestore = true

        adapter.onBindViewHolder(holder, 0)

        assertEquals(View.GONE, header.pages.visibility)
        assertEquals(View.GONE, header.noNewApps.visibility)

        adapter.deferAppsUntilRestore = false
        adapter.onBindViewHolder(holder, 0)

        assertEquals(View.GONE, header.pages.visibility)
        assertEquals(View.VISIBLE, header.noNewApps.visibility)
    }

    @Test
    fun `a nondeferred empty result is bound immediately`() = runTest {
        val context = ContextThemeWrapper(
            ApplicationProvider.getApplicationContext<Context>(),
            R.style.Theme_Main_Light,
        )
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
        val adapter = ListHeaderAdapter(this, owner.lifecycle, {}, {}, "Order", {})
        val holder = adapter.onCreateViewHolder(FrameLayout(context), R.layout.list_header)
        val header = ExploreHeaderBinding.bind(holder.itemView)
        adapter.apps = emptyList()

        adapter.onBindViewHolder(holder, 0)

        assertEquals(View.GONE, header.pages.visibility)
        assertEquals(View.VISIBLE, header.noNewApps.visibility)
    }
}
