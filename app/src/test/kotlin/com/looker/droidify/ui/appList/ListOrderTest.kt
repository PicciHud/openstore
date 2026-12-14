package com.looker.droidify.ui.appList

import com.looker.droidify.database.CursorOwner.Request
import com.looker.droidify.datastore.model.SortOrder
import org.junit.Assert.assertEquals
import org.junit.Test

/** Explore lists the most recently updated apps first; Installed and Updates sort by name. */
class ListOrderTest {

    private fun order(source: AppListFragment.Source): SortOrder =
        when (val request = AppListState().toRequest(source, searchQuery = "")) {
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
}
