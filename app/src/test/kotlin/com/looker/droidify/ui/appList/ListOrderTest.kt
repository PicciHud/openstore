package com.looker.droidify.ui.appList

import com.looker.droidify.database.CursorOwner.Request
import com.looker.droidify.datastore.model.SortOrder
import com.looker.droidify.model.ProductFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** Explore lists the most recently updated apps first; Installed and Updates sort by name. */
class ListOrderTest {

    private fun order(source: AppListFragment.Source): SortOrder =
        when (val request = AppListState().toRequest(source, searchQuery = "", filter = ProductFilter.NONE)) {
            is Request.Available -> request.order
            is Request.Installed -> request.order
            is Request.Updates -> request.order
            else -> error("Unexpected request $request")
        }

    @Test
    fun `each list has its fixed order`() {
        assertEquals(SortOrder.UPDATED, order(AppListFragment.Source.AVAILABLE))
        assertEquals(SortOrder.NAME, order(AppListFragment.Source.INSTALLED))
        assertEquals(SortOrder.NAME, order(AppListFragment.Source.UPDATES))
    }

    @Test
    fun `only Updates invalidates cached rows for confirmation and exclusion changes`() {
        for (source in AppListFragment.Source.entries) {
            fun request(silent: Boolean, revision: Long) =
                AppListState().toRequest(source, "", ProductFilter.NONE, silent, revision)

            val original = request(false, 0)
            if (source == AppListFragment.Source.UPDATES) {
                assertNotEquals(original, request(true, 0))
                assertNotEquals(original, request(false, 1))
            } else {
                assertEquals(original, request(true, 1))
            }
        }
    }
}
