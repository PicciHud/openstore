package com.looker.droidify.ui.selfUpdate

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.model.SelfUpdateRelease
import com.looker.droidify.network.Downloader
import com.looker.droidify.network.NetworkResponse
import com.looker.droidify.network.ProgressListener
import com.looker.droidify.service.SelfUpdateApkVerifier
import com.looker.droidify.ui.selfUpdate.SelfUpdateViewModel.InstallEvent
import com.looker.droidify.ui.selfUpdate.SelfUpdateViewModel.State
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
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
    private lateinit var viewModel: SelfUpdateViewModel

    @Before
    fun setup() {
        dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        downloader = FakeDownloader()
        verifier = mockk()
        viewModel = SelfUpdateViewModel(context, downloader, verifier, dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `valid download emits an event for the current release`() = runTest(dispatcher) {
        val release = release(33)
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

        viewModel.onPendingReleaseChanged(release(34))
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

        viewModel.onPendingReleaseChanged(newRelease)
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

        viewModel.onPendingReleaseChanged(null)
        finishDownload.complete(Unit)
        advanceUntilIdle()

        assertTrue(events.isEmpty())
        assertIs<State.Idle>(viewModel.state.value)
        assertFalse(file.exists())
    }

    private fun TestScope.recordInstalls(): MutableList<InstallEvent> {
        val events = mutableListOf<InstallEvent>()
        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) {
            viewModel.installEvents.collect { events += it }
        }
        return events
    }

    private fun release(build: Int): SelfUpdateRelease {
        val tag = "v0.7.8-openstore.$build"
        return SelfUpdateRelease(
            tagName = tag,
            assets = listOf(
                SelfUpdateRelease.Asset(
                    name = "OpenStore-${tag.removePrefix("v")}.apk",
                    downloadUrl = "https://example.com/$build.apk",
                ),
            ),
        )
    }

    private class FakeDownloader : Downloader {
        var onDownload: suspend (File) -> NetworkResponse = { error("No download stub") }

        override suspend fun headCall(
            url: String,
            headers: Headers.Builder.() -> Unit,
        ): NetworkResponse = error("Not used")

        override suspend fun downloadToFile(
            url: String,
            target: File,
            headers: Headers.Builder.() -> Unit,
            block: ProgressListener?,
        ): NetworkResponse = onDownload(target)
    }
}
