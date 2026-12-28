package com.looker.droidify.ui.appList

import com.looker.droidify.model.ProductFilter
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class NewAppsResultCacheTest {
    private val cache = NewAppsResultCache()
    private val filter = ProductFilter(repositoryId = 1)
    private val result = NewAppsResult(filter, "query", emptyList())

    @Test
    fun `an exact filter query and limit returns the cached result`() {
        cache.put(result, RAIL_LIMIT)

        assertSame(result, cache.get(filter, "query", RAIL_LIMIT))
    }

    @Test
    fun `a different filter query or limit does not reuse the result`() {
        cache.put(result, RAIL_LIMIT)

        assertNull(cache.get(ProductFilter(repositoryId = 2), "query", RAIL_LIMIT))
        assertNull(cache.get(filter, "other", RAIL_LIMIT))
        assertNull(cache.get(filter, "query", NEW_APPS_LIMIT))
    }

    @Test
    fun `a newer result replaces the previous entry`() {
        val newer = NewAppsResult(filter, "query", emptyList())
        cache.put(result, RAIL_LIMIT)

        cache.put(newer, RAIL_LIMIT)

        assertSame(newer, cache.get(filter, "query", RAIL_LIMIT))
    }

    @Test
    fun `a cached empty list is different from no cached result`() {
        assertNull(cache.get(filter, "query", RAIL_LIMIT))

        cache.put(result, RAIL_LIMIT)

        assertSame(result, cache.get(filter, "query", RAIL_LIMIT))
        assertTrue(cache.get(filter, "query", RAIL_LIMIT)?.apps?.isEmpty() == true)
    }
}
