package com.looker.droidify.ui.selfUpdate

import android.content.Context
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.R
import com.looker.droidify.datastore.Settings
import com.looker.droidify.datastore.SettingsRepository
import com.looker.droidify.model.SelfUpdateRelease
import com.looker.droidify.network.Downloader
import com.looker.droidify.network.NetworkResponse
import com.looker.droidify.network.ProgressListener
import com.looker.droidify.service.SelfUpdateApkVerifier
import com.looker.droidify.ui.selfUpdate.SelfUpdateViewModel.InstallEvent
import com.looker.droidify.ui.selfUpdate.SelfUpdateViewModel.State
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import okhttp3.Headers
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class SelfUpdateViewModelTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val success = NetworkResponse.Success(200, null, null)

    private lateinit var dispatcher: CoroutineDispatcher
    private lateinit var downloader: FakeDownloader
    private lateinit var verifier: SelfUpdateApkVerifier
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var pendingSettings: MutableStateFlow<Settings>
    private lateinit var viewModel: SelfUpdateViewModel

    @Before
    fun setup() {
        dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        downloader = FakeDownloader()
        verifier = mockk()
        pendingSettings = MutableStateFlow(Settings())
        settingsRepository = mockk()
        every { settingsRepository.data } returns pendingSettings
        coEvery { settingsRepository.getInitial() } answers { pendingSettings.value }
        viewModel = SelfUpdateViewModel(
            context,
            downloader,
            verifier,
            settingsRepository,
            dispatcher,
        )
    }

    @After
    fun tearDown() {
        viewModel.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    @Test
    fun `valid download emits an event for the current release`() = runTest(dispatcher) {
        val release = release(33)
        setPending(release)
        downloader.onDownload = { file ->
            file.writeText("apk")
            success
        }
        every { verifier.verify(any(), any()) } returns SelfUpdateApkVerifier.Result.Valid
        val events = recordInstalls()

        viewModel.download(release)
        advanceUntilIdle()

        assertIs<State.Ready>(viewModel.state.value)
        val event = events.single()
        assertEquals(release.versionCode, event.versionCode)
        assertTrue(viewModel.isCurrent(release, event.file))
        assertTrue(viewModel.isCurrent(event))
        assertTrue(event.file.name.contains("${release.versionCode}"))
    }

    @Test
    fun `pending change invalidates a ready file and its event`() = runTest(dispatcher) {
        val release = release(33)
        setPending(release)
        downloader.onDownload = { file ->
            file.writeText("apk")
            success
        }
        every { verifier.verify(any(), any()) } returns SelfUpdateApkVerifier.Result.Valid
        val events = recordInstalls()
        viewModel.download(release)
        advanceUntilIdle()
        assertIs<State.Ready>(viewModel.state.value)
        val event = events.single()

        setPending(release(34))
        advanceUntilIdle()

        assertIs<State.Idle>(viewModel.state.value)
        assertFalse(viewModel.isCurrent(release, event.file))
        assertFalse(viewModel.isCurrent(event))
        assertFalse(event.file.exists())
    }

    @Test
    fun `release change during download suppresses the old event`() = runTest(dispatcher) {
        val oldRelease = release(33)
        val newRelease = release(34)
        setPending(oldRelease)
        val started = CompletableDeferred<Unit>()
        val finishOldDownload = CompletableDeferred<Unit>()
        lateinit var oldFile: File
        downloader.onDownload = { file ->
            oldFile = file
            file.writeText("old")
            started.complete(Unit)
            withContext(NonCancellable) { finishOldDownload.await() }
            success
        }
        every { verifier.verify(any(), any()) } returns SelfUpdateApkVerifier.Result.Valid
        val events = recordInstalls()
        viewModel.download(oldRelease)
        started.await()

        setPending(newRelease)
        advanceUntilIdle()
        finishOldDownload.complete(Unit)
        advanceUntilIdle()

        assertTrue(events.isEmpty())
        assertIs<State.Idle>(viewModel.state.value)
        assertFalse(oldFile.exists())

        downloader.onDownload = { file ->
            file.writeText("new")
            success
        }
        viewModel.download(newRelease)
        advanceUntilIdle()

        assertIs<State.Ready>(viewModel.state.value)
        assertEquals(listOf(newRelease.versionCode), events.map { it.versionCode })
        assertTrue(viewModel.isCurrent(newRelease, events.single().file))
    }

    @Test
    fun `clearing pending during download suppresses the old event`() = runTest(dispatcher) {
        val release = release(33)
        setPending(release)
        val started = CompletableDeferred<Unit>()
        val finishDownload = CompletableDeferred<Unit>()
        lateinit var file: File
        downloader.onDownload = { target ->
            file = target
            target.writeText("old")
            started.complete(Unit)
            withContext(NonCancellable) { finishDownload.await() }
            success
        }
        every { verifier.verify(any(), any()) } returns SelfUpdateApkVerifier.Result.Valid
        val events = recordInstalls()
        viewModel.download(release)
        started.await()

        setPending(null)
        advanceUntilIdle()
        finishDownload.complete(Unit)
        advanceUntilIdle()

        assertTrue(events.isEmpty())
        assertIs<State.Idle>(viewModel.state.value)
        assertFalse(file.exists())
    }

    @Test
    fun `latest stored pending is checked before emitting an install event`() = runTest(dispatcher) {
        val release = release(33, "sha256:old")
        setPending(release)
        coEvery { settingsRepository.getInitial() } returns Settings(
            selfUpdatePendingRelease = release(33, "sha256:new"),
        )
        lateinit var file: File
        downloader.onDownload = { target ->
            file = target
            target.writeText("apk")
            success
        }
        every { verifier.verify(any(), any()) } returns SelfUpdateApkVerifier.Result.Valid
        val events = recordInstalls()

        viewModel.download(release)
        advanceUntilIdle()

        assertTrue(events.isEmpty())
        assertIs<State.Idle>(viewModel.state.value)
        assertFalse(file.exists())
    }

    @Test
    fun `same version asset change suppresses the old generation`() = runTest(dispatcher) {
        val oldRelease = release(33, "sha256:old")
        val newRelease = release(33, "sha256:new")
        assertEquals(oldRelease.versionCode, newRelease.versionCode)
        setPending(oldRelease)
        val started = CompletableDeferred<Unit>()
        val finishOldDownload = CompletableDeferred<Unit>()
        lateinit var oldFile: File
        downloader.onDownload = { file ->
            oldFile = file
            file.writeText("old")
            started.complete(Unit)
            withContext(NonCancellable) { finishOldDownload.await() }
            success
        }
        every { verifier.verify(any(), any()) } returns SelfUpdateApkVerifier.Result.Valid
        val events = recordInstalls()
        viewModel.download(oldRelease)
        started.await()

        setPending(newRelease)
        advanceUntilIdle()
        finishOldDownload.complete(Unit)
        advanceUntilIdle()

        assertTrue(events.isEmpty())
        assertIs<State.Idle>(viewModel.state.value)
        assertFalse(oldFile.exists())

        downloader.onDownload = { file ->
            file.writeText("new")
            success
        }
        viewModel.download(newRelease)
        advanceUntilIdle()

        assertIs<State.Ready>(viewModel.state.value)
        val event = events.single()
        assertEquals(oldRelease.versionCode, event.versionCode)
        assertTrue(oldFile.name != event.file.name)
        assertTrue(viewModel.isCurrent(newRelease, event.file))
        assertFalse(viewModel.isCurrent(oldRelease, event.file))
    }

    @Test
    fun `A B A release sequence uses fresh generations and invalidates old events`() = runTest(dispatcher) {
        val releaseA = release(33)
        val releaseB = release(34)
        every { verifier.verify(any(), any()) } returns SelfUpdateApkVerifier.Result.Valid
        val events = recordInstalls()
        lateinit var firstFile: File
        setPending(releaseA)
        downloader.onDownload = { file ->
            firstFile = file
            file.writeText("first")
            success
        }
        viewModel.download(releaseA)
        advanceUntilIdle()
        val firstEvent = events.single()

        setPending(releaseB)
        advanceUntilIdle()
        lateinit var secondFile: File
        downloader.onDownload = { file ->
            secondFile = file
            file.writeText("second")
            success
        }
        viewModel.download(releaseB)
        advanceUntilIdle()
        val secondEvent = events.last()

        setPending(releaseA)
        advanceUntilIdle()
        lateinit var thirdFile: File
        downloader.onDownload = { file ->
            thirdFile = file
            file.writeText("third")
            success
        }
        viewModel.download(releaseA)
        advanceUntilIdle()
        val thirdEvent = events.last()

        assertEquals(3, events.size)
        assertEquals(releaseA.versionCode, firstEvent.versionCode)
        assertEquals(releaseB.versionCode, secondEvent.versionCode)
        assertEquals(releaseA.versionCode, thirdEvent.versionCode)
        assertTrue(firstFile.name != thirdFile.name)
        assertFalse(firstFile.exists())
        assertFalse(secondFile.exists())
        assertTrue(thirdFile.exists())
        assertFalse(viewModel.isCurrent(firstEvent))
        assertFalse(viewModel.isCurrent(secondEvent))
        assertTrue(viewModel.isCurrent(thirdEvent))
    }

    @Test
    fun `downloader exception shows an error and deletes the partial file`() = runTest(dispatcher) {
        val release = release(33)
        setPending(release)
        lateinit var file: File
        downloader.onDownload = { target ->
            file = target
            target.writeText("partial")
            throw IOException("network")
        }
        val events = recordInstalls()

        viewModel.download(release)
        advanceUntilIdle()

        val error = assertIs<State.Error>(viewModel.state.value)
        assertEquals(R.string.self_update_error_download, error.messageRes)
        assertTrue(events.isEmpty())
        assertFalse(file.exists())
    }

    @Test
    fun `verifier exception shows an error and deletes the file`() = runTest(dispatcher) {
        val release = release(33)
        setPending(release)
        lateinit var file: File
        downloader.onDownload = { target ->
            file = target
            target.writeText("apk")
            success
        }
        every { verifier.verify(any(), any()) } throws IOException("broken")
        val events = recordInstalls()

        viewModel.download(release)
        advanceUntilIdle()

        val error = assertIs<State.Error>(viewModel.state.value)
        assertEquals(R.string.self_update_error_verification, error.messageRes)
        assertTrue(events.isEmpty())
        assertFalse(file.exists())
    }

    @Test
    fun `onCleared deletes the partial file of the running download`() = runTest(dispatcher) {
        val release = release(33)
        setPending(release)
        val started = CompletableDeferred<Unit>()
        lateinit var file: File
        downloader.onDownload = { target ->
            file = target
            target.writeText("partial")
            started.complete(Unit)
            CompletableDeferred<Unit>().await() // never completes; cancelled by onCleared
            success
        }
        viewModel.download(release)
        started.await()
        assertTrue(file.exists())

        viewModel.callOnCleared()
        advanceUntilIdle()

        assertFalse(file.exists())
    }

    @Test
    fun `a second tap while downloading does not start another job`() = runTest(dispatcher) {
        val release = release(33)
        setPending(release)
        val started = CompletableDeferred<Unit>()
        downloader.onDownload = { target ->
            target.writeText("apk")
            started.complete(Unit)
            CompletableDeferred<Unit>().await()
            success
        }
        viewModel.download(release)
        started.await()
        assertIs<State.Downloading>(viewModel.state.value)

        viewModel.download(release)
        advanceUntilIdle()

        assertEquals(1, downloader.calls)
    }

    private fun setPending(release: SelfUpdateRelease?) {
        pendingSettings.value = Settings(selfUpdatePendingRelease = release)
    }

    private fun TestScope.recordInstalls(): MutableList<InstallEvent> {
        val events = mutableListOf<InstallEvent>()
        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) {
            viewModel.installEvents.collect { events += it }
        }
        return events
    }

    private fun release(build: Int, digest: String? = null): SelfUpdateRelease {
        val tag = "v0.7.8-openstore.$build"
        return SelfUpdateRelease(
            tagName = tag,
            assets = listOf(
                SelfUpdateRelease.Asset(
                    name = "OpenStore-${tag.removePrefix("v")}.apk",
                    downloadUrl = "https://objects.githubusercontent.com/openstore/$build.apk",
                    digest = digest,
                ),
            ),
        )
    }

    /** Calls the protected `onCleared()` the way the framework does when the ViewModel is cleared. */
    private fun SelfUpdateViewModel.callOnCleared() {
        SelfUpdateViewModel::class.java.getDeclaredMethod("onCleared").apply {
            isAccessible = true
        }.invoke(this)
    }

    private class FakeDownloader : Downloader {
        var onDownload: suspend (File) -> NetworkResponse = { error("No download stub") }
        var calls = 0

        override suspend fun headCall(
            url: String,
            headers: Headers.Builder.() -> Unit,
        ): NetworkResponse = error("Not used")

        override suspend fun downloadToFile(
            url: String,
            target: File,
            headers: Headers.Builder.() -> Unit,
            block: ProgressListener?,
        ): NetworkResponse {
            calls++
            return onDownload(target)
        }
    }
}
