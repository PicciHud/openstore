package com.looker.droidify.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductFilterTest {

    @Test
    fun `a filter is active with categories or a repository`() {
        assertFalse(ProductFilter.NONE.isActive)
        assertTrue(ProductFilter(categories = setOf("Clock")).isActive)
        assertTrue(ProductFilter(repositoryId = 1).isActive)
    }

    @Test
    fun `retain keeps what still exists`() {
        val filter = ProductFilter(categories = setOf("Clock", "Timer"), repositoryId = 1)
        assertEquals(
            ProductFilter(categories = setOf("Clock"), repositoryId = 1),
            filter.retain(categories = setOf("Clock", "Email"), repositoryIds = setOf(1, 2)),
        )
    }

    @Test
    fun `retain drops a missing repository and missing categories`() {
        val filter = ProductFilter(categories = setOf("Clock"), repositoryId = 1)
        assertEquals(
            ProductFilter.NONE,
            filter.retain(categories = setOf("Email"), repositoryIds = setOf(2)),
        )
    }
}
