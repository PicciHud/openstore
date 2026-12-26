package com.looker.droidify.work

import android.app.Notification
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.looker.droidify.datastore.Settings
import com.looker.droidify.datastore.SettingsRepository
import com.looker.droidify.datastore.model.SelfUpdateInterval
import com.looker.droidify.model.SelfUpdateRelease
import com.looker.droidify.service.SelfUpdateManager
import com.looker.droidify.utility.common.extension.notificationManager
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
@RunWith(RobolectricTestRunner::class)
class SelfUpdateWorkerTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val settingsRepository = mockk<SettingsRepository>()
    private val manager = mockk<SelfUpdateManager>()
    private val params = mockk<WorkerParameters>(relaxed = true)

    private lateinit var worker: SelfUpdateWorker

    @Before
    fun setup() {
        // Robolectric resets the application between tests, so the notification shade starts
        // empty for each test.
        worker = SelfUpdateWorker(context, params, settingsRepository, manager)
    }

    @After
    fun tearDown() {
        unmockkObject(WorkManager.Companion)
    }

    private fun release(tag: String): SelfUpdateRelease = SelfUpdateRelease(
        tagName = tag,
        assets = listOf(
            SelfUpdateRelease.Asset(
                name = "OpenStore-${tag.removePrefix("v")}.apk",
                downloadUrl = "https://objects.githubusercontent.com/openstore/app.apk",
            ),
        ),
    )

    private fun enabled(enabled: Boolean) {
        coEvery { settingsRepository.getInitial() } returns Settings(selfUpdateEnabled = enabled)
    }

    private fun notifications(): List<Notification> =
        shadowOf(context.notificationManager!!).allNotifications

    @Test
    fun `disabled automatic checks skip the check`() = runTest {
        enabled(false)

        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        coVerify(exactly = 0) { manager.runAutomatic(any()) }
        assertTrue(notifications().isEmpty())
    }

    @Test
    fun `a new update posts a notification`() = runTest {
        enabled(true)
        coEvery { manager.runAutomatic(any()) } returns SelfUpdateManager.Outcome.UpdateAvailable(
            release("v0.7.8-openstore.33"),
            isNew = true,
        )

        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        assertEquals(1, notifications().size)
    }

    @Test
    fun `an already known update does not notify again`() = runTest {
        enabled(true)
        coEvery { manager.runAutomatic(any()) } returns SelfUpdateManager.Outcome.UpdateAvailable(
            release("v0.7.8-openstore.33"),
            isNew = false,
        )

        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        assertTrue(notifications().isEmpty())
    }

    @Test
    fun `up to date posts nothing`() = runTest {
        enabled(true)
        coEvery { manager.runAutomatic(any()) } returns SelfUpdateManager.Outcome.UpToDate

        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        assertTrue(notifications().isEmpty())
    }

    @Test
    fun `a connection error retries`() = runTest {
        enabled(true)
        coEvery { manager.runAutomatic(any()) } returns SelfUpdateManager.Outcome.Error.NoConnection

        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.retry(), result)
    }

    @Test
    fun `a timeout retries`() = runTest {
        enabled(true)
        coEvery { manager.runAutomatic(any()) } returns SelfUpdateManager.Outcome.Error.Timeout

        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.retry(), result)
    }

    @Test
    fun `an http error does not retry`() = runTest {
        enabled(true)
        coEvery { manager.runAutomatic(any()) } returns SelfUpdateManager.Outcome.Error.Http(403)

        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
    }

    @Test
    fun `an invalid response does not retry`() = runTest {
        enabled(true)
        coEvery { manager.runAutomatic(any()) } returns SelfUpdateManager.Outcome.Error.InvalidResponse

        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        assertTrue(notifications().isEmpty())
    }

    @Test
    fun `an unexpected exception still returns success`() = runTest {
        enabled(true)
        coEvery { manager.runAutomatic(any()) } throws RuntimeException("boom")

        val result = worker.doWork()

        // The worker must not be marked failed with no retry and no log.
        assertEquals(ListenableWorker.Result.success(), result)
        assertTrue(notifications().isEmpty())
    }

    @Test
    fun `a recent automatic check skips the worker`() = runTest {
        coEvery { settingsRepository.getInitial() } returns Settings(
            selfUpdateEnabled = true,
            lastSelfUpdateCheck = Clock.System.now(),
        )

        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        coVerify(exactly = 0) { manager.runAutomatic(any()) }
        assertTrue(notifications().isEmpty())
    }

    @Test
    fun `a rate limited automatic check skips the worker`() = runTest {
        coEvery { settingsRepository.getInitial() } returns Settings(
            selfUpdateEnabled = true,
            selfUpdateRateLimitReset = System.currentTimeMillis() + 60_000L,
        )

        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        coVerify(exactly = 0) { manager.runAutomatic(any()) }
        assertTrue(notifications().isEmpty())
    }

    @Test
    fun `a state change before the manager re-check skips the worker`() = runTest {
        enabled(true)
        coEvery { manager.runAutomatic(any()) } returns null

        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        coVerify(exactly = 1) { manager.runAutomatic(any()) }
        assertTrue(notifications().isEmpty())
    }

    @Test
    fun `initial scheduling keeps an existing periodic work`() {
        val workManager = mockk<WorkManager>(relaxed = true)
        mockkObject(WorkManager.Companion)
        every { WorkManager.Companion.getInstance(context) } returns workManager

        SelfUpdateWorker.schedule(context, SelfUpdateInterval.DAILY, initial = true)

        verify {
            workManager.enqueueUniquePeriodicWork(
                "SelfUpdateWorker",
                ExistingPeriodicWorkPolicy.KEEP,
                any(),
            )
        }
    }

    @Test
    fun `a preference change updates the existing periodic work`() {
        val workManager = mockk<WorkManager>(relaxed = true)
        mockkObject(WorkManager.Companion)
        every { WorkManager.Companion.getInstance(context) } returns workManager

        SelfUpdateWorker.schedule(context, SelfUpdateInterval.DAILY, initial = false)

        verify {
            workManager.enqueueUniquePeriodicWork(
                "SelfUpdateWorker",
                ExistingPeriodicWorkPolicy.UPDATE,
                any(),
            )
        }
    }
}
