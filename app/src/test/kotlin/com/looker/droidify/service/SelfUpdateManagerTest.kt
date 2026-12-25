package com.looker.droidify.service

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.looker.droidify.datastore.PreferenceSettingsRepository
import com.looker.droidify.datastore.Settings
import com.looker.droidify.datastore.model.SelfUpdateInterval
import com.looker.droidify.model.SelfUpdateRelease
import com.looker.droidify.service.SelfUpdateManager.Outcome
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class, ExperimentalTime::class)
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
    fun `reconcile clears an installed pending release without network`() = runTest {
        repository.setSelfUpdateEnabled(false)
        repository.setSelfUpdatePendingRelease(release("v0.7.8-openstore.33"))

        manager.reconcilePendingRelease(1_000_033L)

        assertNull(repository.getInitial().selfUpdatePendingRelease)
        coVerify(exactly = 0) { checker.check(any(), any()) }
    }

    @Test
    fun `reconcile keeps a pending release newer than the installed app`() = runTest {
        repository.setSelfUpdatePendingRelease(release("v0.7.8-openstore.33"))

        manager.reconcilePendingRelease(1_000_032L)

        assertEquals(
            "v0.7.8-openstore.33",
            repository.getInitial().selfUpdatePendingRelease?.tagName,
        )
        coVerify(exactly = 0) { checker.check(any(), any()) }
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
        assertNull(settings.selfUpdateRateLimitReset)
    }

    @Test
    fun `http rate limit reset is persisted`() = runTest {
        coEvery { checker.check(any(), any()) } returns
            SelfUpdateChecker.Result.Error.Http(403, 1_234_567L)

        val outcome = manager.run(1_000_032L)

        val error = assertIs<Outcome.Error.Http>(outcome)
        assertEquals(1_234_567L, error.rateLimitReset)
        assertEquals(1_234_567L, repository.getInitial().selfUpdateRateLimitReset)
    }

    @Test
    fun `automatic check skips during rate limit backoff`() = runTest {
        repository.setSelfUpdateEnabled(true)
        repository.setSelfUpdateRateLimitReset(System.currentTimeMillis() + 60_000L)

        val outcome = manager.runAutomatic(1_000_032L)

        assertNull(outcome)
        coVerify(exactly = 0) { checker.check(any(), any()) }
    }

    @Test
    fun `manual check runs during backoff and clears it after success`() = runTest {
        repository.setSelfUpdateRateLimitReset(System.currentTimeMillis() + 60_000L)
        coEvery { checker.check(any(), any()) } returns
            SelfUpdateChecker.Result.UpToDate("etag-1")

        val outcome = manager.run(1_000_032L)

        assertIs<Outcome.UpToDate>(outcome)
        assertNull(repository.getInitial().selfUpdateRateLimitReset)
        coVerify(exactly = 1) { checker.check(any(), any()) }
    }

    @Test
    fun `rate limit backoff ends at the reset timestamp`() {
        val settings = Settings(selfUpdateRateLimitReset = 2_000L)

        assertFalse(
            SelfUpdateManager.isAutomaticCheckDue(
                settings,
                Instant.fromEpochMilliseconds(1_999L),
            ),
        )
        assertTrue(
            SelfUpdateManager.isAutomaticCheckDue(
                settings,
                Instant.fromEpochMilliseconds(2_000L),
            ),
        )
    }

    @Test
    fun `invalid stored etag is cleared and not sent`() = runTest {
        repository.setSelfUpdateEtag("bad\netag")
        coEvery { checker.check(any(), any()) } returns SelfUpdateChecker.Result.NotModified

        val outcome = manager.run(1_000_032L)

        assertIs<Outcome.UpToDate>(outcome)
        coVerify(exactly = 1) { checker.check(1_000_032L, "") }
        assertEquals("", repository.getInitial().selfUpdateEtag)
    }

    @Test
    fun `a connection error is reported`() = runTest {
        coEvery { checker.check(any(), any()) } returns
            SelfUpdateChecker.Result.Error.NoConnection

        val outcome = manager.run(1_000_032L)

        assertIs<Outcome.Error.NoConnection>(outcome)
    }

    @Test
    fun `automatic check runs when never checked`() = runTest {
        repository.setSelfUpdateEnabled(true)
        coEvery { checker.check(any(), any()) } returns
            SelfUpdateChecker.Result.UpToDate("etag-1")

        val outcome = manager.runAutomatic(1_000_032L)

        assertIs<Outcome.UpToDate>(outcome)
        coVerify(exactly = 1) { checker.check(1_000_032L, "") }
    }

    @Test
    fun `automatic check skips when disabled`() = runTest {
        repository.setSelfUpdateEnabled(false)

        val outcome = manager.runAutomatic(1_000_032L)

        assertNull(outcome)
        coVerify(exactly = 0) { checker.check(any(), any()) }
    }

    @Test
    fun `automatic check skips when the last check is recent`() = runTest {
        repository.setSelfUpdateEnabled(true)
        repository.setLastSelfUpdateCheck()

        val outcome = manager.runAutomatic(1_000_032L)

        assertNull(outcome)
        coVerify(exactly = 0) { checker.check(any(), any()) }
    }

    @Test
    fun `manual check runs when automatic is disabled and not due`() = runTest {
        repository.setSelfUpdateEnabled(false)
        repository.setLastSelfUpdateCheck()
        coEvery { checker.check(any(), any()) } returns
            SelfUpdateChecker.Result.UpToDate("etag-1")

        val outcome = manager.run(1_000_032L)

        assertIs<Outcome.UpToDate>(outcome)
        coVerify(exactly = 1) { checker.check(any(), any()) }
    }

    @Test
    fun `automatic check is due exactly at the interval boundary`() {
        val settings = Settings(
            selfUpdateInterval = SelfUpdateInterval.EVERY_12_HOURS,
            lastSelfUpdateCheck = Instant.fromEpochMilliseconds(1_000L),
        )

        assertFalse(
            SelfUpdateManager.isAutomaticCheckDue(
                settings,
                Instant.fromEpochMilliseconds(43_200_999L),
            ),
        )
        assertTrue(
            SelfUpdateManager.isAutomaticCheckDue(
                settings,
                Instant.fromEpochMilliseconds(43_201_000L),
            ),
        )
    }

    @Test
    fun `concurrent manual checks are serialized`() = runTest {
        val active = AtomicInteger(0)
        val maxActive = AtomicInteger(0)
        coEvery { checker.check(any(), any()) } coAnswers {
            val current = active.incrementAndGet()
            maxActive.getAndUpdate { previous -> maxOf(previous, current) }
            delay(25)
            active.decrementAndGet()
            SelfUpdateChecker.Result.UpToDate("etag-1")
        }

        val first = async { manager.run(1_000_032L) }
        val second = async { manager.run(1_000_032L) }
        first.await()
        second.await()

        assertEquals(1, maxActive.get())
        coVerify(exactly = 2) { checker.check(any(), any()) }
    }

    @Test
    fun `automatic check does not repeat a manual check completed while it waited`() = runTest {
        repository.setSelfUpdateEnabled(true)
        val manualStarted = CompletableDeferred<Unit>()
        val finishManual = CompletableDeferred<Unit>()
        coEvery { checker.check(any(), any()) } coAnswers {
            manualStarted.complete(Unit)
            finishManual.await()
            SelfUpdateChecker.Result.UpToDate("etag-1")
        }

        val manual = async { manager.run(1_000_032L) }
        manualStarted.await()
        val automatic = async { manager.runAutomatic(1_000_032L) }
        yield()
        finishManual.complete(Unit)

        manual.await()
        val automaticOutcome = automatic.await()

        assertNull(automaticOutcome)
        coVerify(exactly = 1) { checker.check(any(), any()) }
    }

    @Test
    fun `automatic check does not repeat a failed manual check completed while it waited`() = runTest {
        repository.setSelfUpdateEnabled(true)
        val manualStarted = CompletableDeferred<Unit>()
        val finishManual = CompletableDeferred<Unit>()
        coEvery { checker.check(any(), any()) } coAnswers {
            manualStarted.complete(Unit)
            finishManual.await()
            SelfUpdateChecker.Result.Error.Http(403)
        }

        val manual = async { manager.run(1_000_032L) }
        manualStarted.await()
        val automatic = async { manager.runAutomatic(1_000_032L) }
        yield()
        finishManual.complete(Unit)

        assertIs<Outcome.Error.Http>(manual.await())
        assertNull(automatic.await())
        coVerify(exactly = 1) { checker.check(any(), any()) }
    }

    @Test
    fun `automatic check does not repeat an exceptional manual check completed while it waited`() = runTest {
        repository.setSelfUpdateEnabled(true)
        val manualStarted = CompletableDeferred<Unit>()
        val finishManual = CompletableDeferred<Unit>()
        coEvery { checker.check(any(), any()) } coAnswers {
            manualStarted.complete(Unit)
            finishManual.await()
            throw IllegalStateException("boom")
        }

        val manual = async { runCatching { manager.run(1_000_032L) } }
        manualStarted.await()
        val automatic = async { manager.runAutomatic(1_000_032L) }
        yield()
        finishManual.complete(Unit)

        val failure = assertIs<IllegalStateException>(manual.await().exceptionOrNull())
        assertEquals("boom", failure.message)
        assertNull(automatic.await())
        coVerify(exactly = 1) { checker.check(any(), any()) }
    }

    @Test
    fun `a later automatic check is allowed after a failed manual check`() = runTest {
        repository.setSelfUpdateEnabled(true)
        coEvery { checker.check(any(), any()) } returns
            SelfUpdateChecker.Result.Error.Http(403)

        assertIs<Outcome.Error.Http>(manager.run(1_000_032L))
        assertIs<Outcome.Error.Http>(manager.runAutomatic(1_000_032L))

        coVerify(exactly = 2) { checker.check(any(), any()) }
    }
}
