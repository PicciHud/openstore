package com.looker.droidify.database

import com.looker.droidify.model.Repository
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The install intent accepts only files that belong to a stored release (R-20 fix). */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class ReleaseFileLookupTest {

    private val release = testRelease(2, "aaaa")

    @Before
    fun setUp() {
        initLegacyDatabase()
        val repository = Database.RepositoryAdapter.put(
            Repository.newRepository("https://example.org/lookup/repo", "", ""),
        )
        Database.UpdaterAdapter.createTemporaryTable()
        Database.UpdaterAdapter.putTemporary(
            listOf(testProduct(repository.id, "com.example.lookup", listOf(release))),
        )
        Database.UpdaterAdapter.finishTemporary(repository, true)
    }

    @Test
    fun `release file of the package is known`() {
        assertTrue(Database.ProductAdapter.hasReleaseFile("com.example.lookup", release.cacheFileName))
    }

    @Test
    fun `release file of another package is unknown`() {
        assertFalse(Database.ProductAdapter.hasReleaseFile("com.example.other", release.cacheFileName))
    }

    @Test
    fun `other file name is unknown`() {
        assertFalse(Database.ProductAdapter.hasReleaseFile("com.example.lookup", "other.apk"))
    }
}
