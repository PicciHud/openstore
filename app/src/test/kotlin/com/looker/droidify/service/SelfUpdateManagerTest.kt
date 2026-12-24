package com.looker.droidify.service

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.looker.droidify.datastore.PreferenceSettingsRepository
import com.looker.droidify.model.SelfUpdateRelease
import com.looker.droidify.service.SelfUpdateManager.Outcome
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class SelfUpdateManagerTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private val testDispatcher = UnconfinedTestDispatcher()
    private val testScope = TestScope(testDispatcher)

    private lateinit var repository: PreferenceSettingsRepository
    private val checker = mockk<SelfUpdateChecker>()
    private lateinit var manager: SelfUpdateManager

    @Before
    fun setup() {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = testScope,
            produceFile = { File(tmpFolder.newFolder(), "test_settings.preferences_pb") },
        )
        repository = PreferenceSettingsRepository(dataStore, mockk(relaxed = true))
        manager = SelfUpdateManager(checker, repository)
    }

    private fun release(tag: String): SelfUpdateRelease = SelfUpdateRelease(
        tagName = tag,
        assets = listOf(
            SelfUpdateRelease.Asset(
                name = "OpenStore-${tag.removePrefix("v")}.apk",
                downloadUrl = "https://example.com/app.apk",
            ),
        ),
    )

    @Test
    fun `update available is persisted and marked new`() = runTest {
        coEvery { checker.check(any(), any()) } returns
            SelfUpdateChecker.Result.UpdateAvailable(release("v0.7.8-openstore.33"), "etag-1")

        val outcome = manager.run(1_000_032L)

        val update = assertIs<Outcome.UpdateAvailable>(outcome)
        assertTrue(update.isNew)
        assertEquals("v0.7.8-openstore.33", update.release.tagName)
        val settings = repository.getInitial()
        assertEquals("v0.7.8-openstore.33", settings.selfUpdatePendingRelease?.tagName)
        assertEquals("etag-1", settings.selfUpdateEtag)
        assertNotNull(settings.lastSelfUpdateCheck)
    }

    @Test
    fun `the same update again is not new`() = runTest {
        repository.setSelfUpdatePendingRelease(release("v0.7.8-openstore.33"))
        coEvery { checker.check(any(), any()) } returns
            SelfUpdateChecker.Result.UpdateAvailable(release("v0.7.8-openstore.33"), "etag-1")

        val outcome = manager.run(1_000_032L)

        val update = assertIs<Outcome.UpdateAvailable>(outcome)
        assertFalse(update.isNew)
    }

    @Test
    fun `not modified keeps the pending update`() = runTest {
        repository.setSelfUpdatePendingRelease(release("v0.7.8-openstore.33"))
        coEvery { checker.check(any(), any()) } returns SelfUpdateChecker.Result.NotModified

        val outcome = manager.run(1_000_032L)

        val update = assertIs<Outcome.UpdateAvailable>(outcome)
        assertFalse(update.isNew)
        assertEquals("v0.7.8-openstore.33", update.release.tagName)
        assertEquals(
            "v0.7.8-openstore.33",
            repository.getInitial().selfUpdatePendingRelease?.tagName,
        )
    }

    @Test
    fun `not modified without a pending release is up to date`() = runTest {
        coEvery { checker.check(any(), any()) } returns SelfUpdateChecker.Result.NotModified

        val outcome = manager.run(1_000_032L)

        assertIs<Outcome.UpToDate>(outcome)
    }

    @Test
    fun `a stale pending release is dropped after the app was updated`() = runTest {
        repository.setSelfUpdatePendingRelease(release("v0.7.8-openstore.33"))
        coEvery { checker.check(any(), any()) } returns SelfUpdateChecker.Result.NotModified

        // The installed app is now the pending release itself.
        val outcome = manager.run(1_000_033L)

        assertIs<Outcome.UpToDate>(outcome)
        assertNull(repository.getInitial().selfUpdatePendingRelease)
    }

    @Test
    fun `up to date clears the pending release and stores the etag`() = runTest {
        repository.setSelfUpdatePendingRelease(release("v0.7.8-openstore.33"))
        coEvery { checker.check(any(), any()) } returns
            SelfUpdateChecker.Result.UpToDate("etag-2")

        val outcome = manager.run(1_000_033L)

        assertIs<Outcome.UpToDate>(outcome)
        val settings = repository.getInitial()
        assertNull(settings.selfUpdatePendingRelease)
        assertEquals("etag-2", settings.selfUpdateEtag)
        assertNotNull(settings.lastSelfUpdateCheck)
    }

    @Test
    fun `an http error persists nothing`() = runTest {
        coEvery { checker.check(any(), any()) } returns
            SelfUpdateChecker.Result.Error.Http(403)

        val outcome = manager.run(1_000_032L)

        val error = assertIs<Outcome.Error.Http>(outcome)
        assertEquals(403, error.code)
        val settings = repository.getInitial()
        assertEquals("", settings.selfUpdateEtag)
        assertNull(settings.lastSelfUpdateCheck)
        assertNull(settings.selfUpdatePendingRelease)
    }

    @Test
    fun `a connection error is reported`() = runTest {
        coEvery { checker.check(any(), any()) } returns
            SelfUpdateChecker.Result.Error.NoConnection

        val outcome = manager.run(1_000_032L)

        assertIs<Outcome.Error.NoConnection>(outcome)
    }
}
