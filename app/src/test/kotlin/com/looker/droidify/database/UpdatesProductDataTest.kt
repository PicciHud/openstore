package com.looker.droidify.database

import com.looker.droidify.datastore.model.SortOrder
import com.looker.droidify.model.InstalledItem
import com.looker.droidify.model.ProductItem
import com.looker.droidify.model.Repository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Updates list reads the full product of each row; the other lists do not. */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class UpdatesProductDataTest {

    private lateinit var repository: Repository

    @Before
    fun setUp() {
        initLegacyDatabase()
        repository = putTestRepository("https://example.org/fdroid/repo")
        val product = testProduct(
            repository.id,
            "com.example.app",
            listOf(testRelease(2, "aaaa").copy(size = 4096)),
        ).copy(whatsNew = "Faster sync")
        Database.UpdaterAdapter.createTemporaryTable()
        Database.UpdaterAdapter.putTemporary(listOf(product))
        Database.UpdaterAdapter.finishTemporary(repository, true)
        Database.InstalledAdapter.put(InstalledItem("com.example.app", "v1", 1, "aaaa"))
    }

    private fun query(installed: Boolean, updates: Boolean) = Database.ProductAdapter.query(
        installed = installed,
        updates = updates,
        searchQuery = "",
        section = ProductItem.Section.All,
        order = SortOrder.NAME,
        signal = null,
    )

    @Test
    fun `an Updates row carries the new release and its changes`() {
        query(installed = true, updates = true).use { cursor ->
            assertEquals(1, cursor.count)
            cursor.moveToFirst()
            val product = Database.ProductAdapter.transformUpdateProduct(cursor)!!
            assertEquals("v2", product.version)
            assertEquals(4096L, product.displayRelease?.size)
            assertEquals("Faster sync", product.whatsNew)
            assertEquals(repository.id, product.repositoryId)
            assertEquals("com.example.app", Database.ProductAdapter.transformItem(cursor).packageName)
        }
    }

    @Test
    fun `other lists do not load the full product`() {
        query(installed = true, updates = false).use { cursor ->
            cursor.moveToFirst()
            assertNull(Database.ProductAdapter.transformUpdateProduct(cursor))
        }
        query(installed = false, updates = false).use { cursor ->
            cursor.moveToFirst()
            assertNull(Database.ProductAdapter.transformUpdateProduct(cursor))
        }
    }
}
