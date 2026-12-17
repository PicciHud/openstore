package com.looker.droidify.database

import com.looker.droidify.datastore.model.SortOrder
import com.looker.droidify.model.CategoryGroup
import com.looker.droidify.model.ProductFilter
import com.looker.droidify.model.Repository
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The filter of Explore in Database.ProductAdapter.query: category group and repository. */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class ProductFilterQueryTest {

    private lateinit var first: Repository
    private lateinit var second: Repository

    @Before
    fun setUp() {
        initLegacyDatabase()
        first = putTestRepository("https://example.org/first/repo")
        second = putTestRepository("https://example.org/second/repo")
        putApps(
            first,
            "com.example.chess" to listOf("Board Game", "Puzzle Game"),
            "com.example.clock" to listOf("Clock"),
        )
        putApps(
            second,
            "com.example.cards" to listOf("Card Game"),
            "com.example.mail" to listOf("Email", "New Category"),
        )
    }

    private fun putApps(repository: Repository, vararg apps: Pair<String, List<String>>) {
        Database.UpdaterAdapter.createTemporaryTable()
        Database.UpdaterAdapter.putTemporary(
            apps.map { (packageName, categories) ->
                testProduct(repository.id, packageName, listOf(testRelease(1, "aaaa")))
                    .copy(categories = categories)
            },
        )
        Database.UpdaterAdapter.finishTemporary(repository, true)
    }

    private fun query(filter: ProductFilter, searchQuery: String = ""): List<String> =
        Database.ProductAdapter.query(
            installed = false,
            updates = false,
            searchQuery = searchQuery,
            filter = filter,
            order = SortOrder.NAME,
            signal = null,
        ).use { cursor ->
            val column = cursor.getColumnIndexOrThrow("package_name")
            buildList { while (cursor.moveToNext()) add(cursor.getString(column)) }
        }

    @Test
    fun `no filter lists every app`() {
        assertEquals(4, query(ProductFilter.NONE).size)
    }

    @Test
    fun `a group lists the apps of any of its categories, each once`() {
        assertEquals(
            listOf("com.example.cards", "com.example.chess"),
            query(ProductFilter(group = CategoryGroup.GAMES)),
        )
    }

    @Test
    fun `the group Other lists the apps of unknown categories`() {
        assertEquals(
            listOf("com.example.mail"),
            query(ProductFilter(group = CategoryGroup.OTHER)),
        )
    }

    @Test
    fun `a repository lists only its apps`() {
        assertEquals(
            listOf("com.example.chess", "com.example.clock"),
            query(ProductFilter(repositoryId = first.id)),
        )
    }

    @Test
    fun `group and repository apply together`() {
        assertEquals(
            listOf("com.example.cards"),
            query(ProductFilter(CategoryGroup.GAMES, second.id)),
        )
        assertEquals(
            emptyList<String>(),
            query(ProductFilter(CategoryGroup.COMMUNICATION, first.id)),
        )
    }

    @Test
    fun `the filter applies to a search too`() {
        val filter = ProductFilter(CategoryGroup.GAMES, first.id)
        assertEquals(listOf("com.example.chess"), query(filter, "chess"))
        assertEquals(emptyList<String>(), query(filter, "mail"))
    }
}
