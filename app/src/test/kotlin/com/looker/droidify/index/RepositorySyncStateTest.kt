package com.looker.droidify.index

import com.looker.droidify.database.Database
import com.looker.droidify.database.initLegacyDatabase
import com.looker.droidify.database.putTestRepository
import com.looker.droidify.model.Repository
import com.looker.droidify.utility.common.result.Result
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class RepositorySyncStateTest {

    private lateinit var repository: Repository

    @Before
    fun setUp() {
        initLegacyDatabase()
        repository = putTestRepository("https://example.org/sync-state/repo")
    }

    @Test
    fun `an unchanged successful sync records the attempt and clears the error`() {
        Database.RepositoryAdapter.put(
            repository.copy(
                name = "Fresh name",
                fingerprint = "fresh-fingerprint",
                updated = 41L,
                timestamp = 42L,
                lastSync = 1L,
                lastError = "old error",
            ),
        )

        assertTrue(RepositorySyncState.recordResult(repository.id, Result.Success(false), 100L))

        val stored = Database.RepositoryAdapter.get(repository.id)!!
        assertEquals(100L, stored.lastSync)
        assertEquals("", stored.lastError)
        assertEquals("Fresh name", stored.name)
        assertEquals("fresh-fingerprint", stored.fingerprint)
        assertEquals(41L, stored.updated)
        assertEquals(42L, stored.timestamp)
    }

    @Test
    fun `a changed successful sync records the attempt too`() {
        assertTrue(RepositorySyncState.recordResult(repository.id, Result.Success(true), 100L))

        val stored = Database.RepositoryAdapter.get(repository.id)!!
        assertEquals(100L, stored.lastSync)
        assertEquals("", stored.lastError)
    }

    @Test
    fun `an error records its message without replacing index metadata`() {
        Database.RepositoryAdapter.put(repository.copy(updated = 41L, timestamp = 42L))

        assertTrue(
            RepositorySyncState.recordResult(
                repository.id,
                Result.Error<Boolean>(
                    RepositoryUpdater.UpdateException(
                        RepositoryUpdater.ErrorType.HTTP,
                        "HTTP 404",
                    ),
                ),
                100L,
            ),
        )

        val stored = Database.RepositoryAdapter.get(repository.id)!!
        assertEquals(100L, stored.lastSync)
        assertEquals("HTTP 404", stored.lastError)
        assertEquals(41L, stored.updated)
        assertEquals(42L, stored.timestamp)
    }

    @Test
    fun `an error without a message has a readable fallback`() {
        assertTrue(
            RepositorySyncState.recordResult(
                repository.id,
                Result.Error<Boolean>(null),
                100L,
            ),
        )

        assertEquals("Unknown error", Database.RepositoryAdapter.get(repository.id)!!.lastError)
    }

    @Test
    fun `a cancellation does not record an attempt`() {
        assertFalse(
            RepositorySyncState.recordException(
                repository.id,
                CancellationException("cancelled"),
                100L,
            ),
        )

        val stored = Database.RepositoryAdapter.get(repository.id)!!
        assertEquals(0L, stored.lastSync)
        assertEquals("", stored.lastError)
    }

    @Test
    fun `a disabled or deleted repository is not changed`() {
        Database.RepositoryAdapter.put(repository.enable(false))
        assertFalse(RepositorySyncState.recordResult(repository.id, Result.Success(true), 100L))
        assertEquals(0L, Database.RepositoryAdapter.get(repository.id)!!.lastSync)

        Database.RepositoryAdapter.markAsDeleted(repository.id)
        assertFalse(RepositorySyncState.recordResult(repository.id, Result.Success(true), 100L))
        assertNull(Database.RepositoryAdapter.get(repository.id))
    }
}
