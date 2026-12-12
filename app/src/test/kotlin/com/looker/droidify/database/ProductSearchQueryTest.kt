package com.looker.droidify.database

import com.looker.droidify.datastore.model.SortOrder
import com.looker.droidify.model.ProductItem
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Characterization tests for the app list search (Database.ProductAdapter.query). They record
 * today's results and ranking before the search changes.
 */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class ProductSearchQueryTest {

    @Before
    fun setUp() {
        initLegacyDatabase()
        val repository = putTestRepository("https://example.org/search/repo")
        fun product(packageName: String, name: String, summary: String = "", description: String = "") =
            testProduct(repository.id, packageName, listOf(testRelease(1, "aaaa")))
                .copy(name = name, summary = summary, description = description)
        Database.UpdaterAdapter.createTemporaryTable()
        Database.UpdaterAdapter.putTemporary(
            listOf(
                product("com.example.pro", "Messenger Pro"),
                product("com.example.lite", "Messenger Lite"),
                product("org.messenger.app", "Chat"),
                product("com.example.alpha", "Alpha", description = "Best messenger ever"),
                product("com.example.notes", "Notes", summary = "Write messenger notes"),
                product("com.example.free", "100% Free"),
                product("com.example.top", "Top 100 apps"),
                product("com.example.snake_case", "Snake"),
            ),
        )
        Database.UpdaterAdapter.finishTemporary(repository, true)
    }

    private fun search(query: String, order: SortOrder = SortOrder.NAME): List<String> =
        Database.ProductAdapter.query(
            installed = false,
            updates = false,
            searchQuery = query,
            section = ProductItem.Section.All,
            order = order,
            signal = null,
        ).use { cursor ->
            val column = cursor.getColumnIndexOrThrow("package_name")
            buildList { while (cursor.moveToNext()) add(cursor.getString(column)) }
        }

    @Test
    fun `name and summary rank above package name, package name above description`() {
        assertEquals(
            listOf(
                "com.example.lite",
                "com.example.pro",
                "com.example.notes",
                "org.messenger.app",
                "com.example.alpha",
            ),
            search("messenger"),
        )
    }

    @Test
    fun `search ignores case`() {
        assertEquals(search("messenger"), search("MESSENGER"))
    }

    @Test
    fun `no match gives no result`() {
        assertEquals(emptyList<String>(), search("zzz"))
    }

    // Today a typo finds nothing; fuzzy search will change this.
    @Test
    fun `a typo finds nothing`() {
        assertEquals(emptyList<String>(), search("mesenger"))
    }

    @Test
    fun `percent sign is a plain character`() {
        assertEquals(listOf("com.example.free"), search("100%"))
    }

    @Test
    fun `underscore is a plain character`() {
        assertEquals(listOf("com.example.snake_case"), search("_"))
    }

    @Test
    fun `empty search lists every app by name`() {
        assertEquals(8, search("").size)
        assertEquals("com.example.free", search("").first())
    }
}
