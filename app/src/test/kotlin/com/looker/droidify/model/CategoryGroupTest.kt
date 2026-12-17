package com.looker.droidify.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryGroupTest {

    @Test
    fun `each category belongs to one group`() {
        val names = CategoryGroup.entries.flatMap { it.categories }
        assertEquals(names.size, names.toSet().size)
        assertEquals(names.toSet(), CategoryGroup.knownCategories)
    }

    @Test
    fun `only Other lists no category`() {
        assertEquals(
            listOf(CategoryGroup.OTHER),
            CategoryGroup.entries.filter { it.categories.isEmpty() },
        )
    }

    @Test
    fun `each group has its own icon and title`() {
        val groups = CategoryGroup.entries
        assertEquals(groups.size, groups.map { it.iconResId }.toSet().size)
        assertEquals(groups.size, groups.map { it.titleResId }.toSet().size)
    }

    // The 17 categories that F-Droid had before the detailed ones. Smaller repositories still
    // use them.
    @Test
    fun `the older F-Droid categories have a group`() {
        val names = listOf(
            "Connectivity", "Development", "Games", "Graphics", "Internet", "Money", "Multimedia",
            "Navigation", "Phone & SMS", "Reading", "Science & Education", "Security",
            "Sports & Health", "System", "Theming", "Time", "Writing",
        )
        assertTrue(names.none { CategoryGroup.of(it) == CategoryGroup.OTHER })
    }

    @Test
    fun `an unknown category belongs to Other`() {
        assertEquals(CategoryGroup.GAMES, CategoryGroup.of("Board Game"))
        assertEquals(CategoryGroup.OTHER, CategoryGroup.of("New Category"))
    }
}
