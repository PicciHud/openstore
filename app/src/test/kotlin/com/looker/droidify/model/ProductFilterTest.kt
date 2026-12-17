package com.looker.droidify.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductFilterTest {

    private val filter = ProductFilter(group = CategoryGroup.GAMES, repositoryId = 1)

    @Test
    fun `a filter is active with a group or a repository`() {
        assertFalse(ProductFilter.NONE.isActive)
        assertTrue(ProductFilter(group = CategoryGroup.GAMES).isActive)
        assertTrue(ProductFilter(repositoryId = 1).isActive)
    }

    @Test
    fun `retain keeps what still exists`() {
        assertEquals(
            filter,
            filter.retain(listOf(CategoryGroup.GAMES, CategoryGroup.OTHER), setOf(1L, 2L)),
        )
    }

    @Test
    fun `retain drops a missing group or repository`() {
        assertEquals(
            ProductFilter(repositoryId = 1),
            filter.retain(listOf(CategoryGroup.OTHER), setOf(1L)),
        )
        assertEquals(
            ProductFilter(group = CategoryGroup.GAMES),
            filter.retain(listOf(CategoryGroup.GAMES), setOf(2L)),
        )
    }
}
