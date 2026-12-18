package com.looker.droidify.database

import app.cash.turbine.test
import com.looker.droidify.datastore.model.SortOrder
import com.looker.droidify.model.InstalledItem
import com.looker.droidify.model.Product
import com.looker.droidify.model.ProductItem
import com.looker.droidify.model.Release
import com.looker.droidify.model.Repository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class FavouritesQueryTest {
    private lateinit var first: Repository
    private lateinit var second: Repository
    private val app = "com.example.notes"

    @Before
    fun setUp() {
        initLegacyDatabase()
        first = putTestRepository("https://example.org/first/repo")
        second = putTestRepository("https://example.org/second/repo")
    }

    private fun product(repository: Repository, version: Long, signer: String = "aaaa") =
        testProduct(repository.id, app, listOf(testRelease(version, signer)))
            .copy(icon = "notes-${repository.id}-$version.png")

    private fun sync(repository: Repository, vararg products: Product) {
        Database.UpdaterAdapter.createTemporaryTable()
        Database.UpdaterAdapter.putTemporary(products.toList())
        assertTrue(Database.UpdaterAdapter.finishTemporary(repository, true))
    }

    private fun explore(skip: Boolean = false): ProductItem = Database.ProductAdapter.query(
        installed = false,
        updates = false,
        skipSignatureCheck = skip,
        searchQuery = "",
        order = SortOrder.UPDATED,
        signal = null,
    ).use { cursor ->
        assertEquals(1, cursor.count)
        assertTrue(cursor.moveToFirst())
        Database.ProductAdapter.transformItem(cursor)
    }

    @Test
    fun `a sync updates the selected version and icon while Favourites stays open`() = runBlocking {
        sync(first, product(first, 18))
        Database.ProductAdapter.getFavouritesStream(listOf(app), false).test {
            assertEquals("v18", awaitItem().single().version)
            val newer = product(second, 19)
            sync(second, newer)
            val row = awaitItem().single()
            assertEquals(explore(), row)
            assertEquals(second.id, row.repositoryId)
            assertEquals("v19", row.version)
            assertEquals(newer.icon, row.icon)
            Database.RepositoryAdapter.put(second.enable(false))
            assertEquals(first.id, awaitItem().single().repositoryId)
            Database.RepositoryAdapter.markAsDeleted(first.id)
            assertTrue(awaitItem().isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a newer incompatible version does not replace a compatible one`() = runBlocking {
        sync(first, product(first, 2))
        val incompatible = testRelease(3, "aaaa").copy(
            incompatibilities = listOf(Release.Incompatibility.MinSdk),
        )
        sync(second, testProduct(second.id, app, listOf(incompatible)))
        val row = Database.ProductAdapter.getFavouritesStream(listOf(app), false).first().single()
        assertEquals(first.id, row.repositoryId)
        assertEquals(explore(), row)
    }

    @Test
    fun `installed signer and ignored versions follow Explore`() = runBlocking {
        sync(first, product(first, 2))
        sync(second, product(second, 3, "bbbb"))
        Database.InstalledAdapter.put(InstalledItem(app, "v1", 1, "aaaa"))
        val favourites = Database.ProductAdapter.getFavouritesStream(listOf(app), false)
        val matching = favourites.first().single()
        assertEquals(explore(), matching)
        assertEquals(first.id, matching.repositoryId)
        assertTrue(matching.canUpdate)
        Database.LockAdapter.put(app to 2L)
        assertFalse(favourites.first().single().canUpdate)
        val unchecked = Database.ProductAdapter.getFavouritesStream(listOf(app), true).first().single()
        assertEquals(explore(skip = true), unchecked)
        assertEquals(second.id, unchecked.repositoryId)
    }

    @Test
    fun `equal versions keep the same icon regardless of sync order`() = runBlocking {
        sync(second, product(second, 2))
        sync(first, product(first, 2))
        val favourites = Database.ProductAdapter.getFavouritesStream(listOf(app), false)
        val row = favourites.first().single()
        assertEquals(first.id, row.repositoryId)
        assertEquals(explore(), row)
        sync(second, product(second, 2))
        assertEquals(row, favourites.first().single())
        assertEquals(row, explore())
    }

    @Test
    fun `saved order survives missing entries and multiple batches`() = runBlocking {
        val other = "com.example.clock"
        val last = "com.example.browser"
        sync(
            first,
            product(first, 1),
            product(first, 2).copy(packageName = other),
            product(first, 3).copy(packageName = "com.example.unlisted"),
            product(first, 4).copy(packageName = last),
        )
        val names = listOf(app, other) + List(1000) { "com.example.missing$it" } + last
        val rows = Database.ProductAdapter.getFavouritesStream(names, false).first()
        assertEquals(listOf(app, other, last), rows.map { it.packageName })
        assertTrue(Database.ProductAdapter.getFavouritesStream(emptyList(), false).first().isEmpty())
    }
}
