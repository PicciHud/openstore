package com.looker.droidify.database

import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.model.Repository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A sync that finishes after the user disabled or deleted its repository must not
 * bring the repository or its products back (R-28 fix).
 */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class UpdaterCommitTest {

    private lateinit var repository: Repository

    @Before
    fun setUp() {
        Database.init(ApplicationProvider.getApplicationContext())
        repository = Database.RepositoryAdapter.put(
            Repository.newRepository(
                address = "https://example.org/commit/repo",
                fingerprint = "",
                authentication = "",
            ),
        )
    }

    /** Runs the updater's database steps; [meanwhile] runs between parsing and commit. */
    private fun syncWith(packageName: String, meanwhile: () -> Unit = {}): Boolean {
        Database.UpdaterAdapter.createTemporaryTable()
        Database.UpdaterAdapter.putTemporary(
            listOf(testProduct(repository.id, packageName, listOf(testRelease(1, "aaaa")))),
        )
        meanwhile()
        return Database.UpdaterAdapter.finishTemporary(repository, true)
    }

    private fun stored(packageName: String) =
        Database.ProductAdapter.get(packageName, null).map { it.packageName }

    @Test
    fun `commit replaces products of an enabled repository`() {
        assertTrue(syncWith("com.example.first"))
        assertEquals(listOf("com.example.first"), stored("com.example.first"))

        assertTrue(syncWith("com.example.second"))
        assertEquals(emptyList<String>(), stored("com.example.first"))
        assertEquals(listOf("com.example.second"), stored("com.example.second"))
    }

    @Test
    fun `repository disabled during sync stays disabled and gets no products`() {
        val committed = syncWith("com.example.disabled") {
            Database.RepositoryAdapter.put(repository.enable(false))
        }
        assertFalse(committed)
        assertEquals(emptyList<String>(), stored("com.example.disabled"))
        assertFalse(Database.RepositoryAdapter.get(repository.id)!!.enabled)
    }

    @Test
    fun `repository deleted during sync stays deleted`() {
        val committed = syncWith("com.example.deleted") {
            Database.RepositoryAdapter.markAsDeleted(repository.id)
        }
        assertFalse(committed)
        assertEquals(emptyList<String>(), stored("com.example.deleted"))
        assertNull(Database.RepositoryAdapter.get(repository.id))
    }

    @Test
    fun `failed sync drops temporary tables and keeps old products`() {
        assertTrue(syncWith("com.example.kept"))
        Database.UpdaterAdapter.createTemporaryTable()
        assertFalse(Database.UpdaterAdapter.finishTemporary(repository, false))
        assertEquals(listOf("com.example.kept"), stored("com.example.kept"))
    }
}
