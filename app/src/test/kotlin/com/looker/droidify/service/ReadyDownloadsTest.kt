package com.looker.droidify.service

import com.looker.droidify.database.testRelease
import com.looker.droidify.model.Release
import com.looker.droidify.service.DownloadService.DownloadState
import com.looker.droidify.service.DownloadService.State
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/** The version that an app page installs is the one that the user chose. */
class ReadyDownloadsTest {

    private val old = testRelease(1, "aaaa")
    private val new = testRelease(2, "aaaa")

    private val state = MutableStateFlow(DownloadState())
    private val ready = ReadyDownloads(state)
    private val scope = CoroutineScope(Dispatchers.Unconfined)

    @After
    fun tearDown() = scope.cancel()

    /** The versions that an app page installs. It collects at once, as on the main thread. */
    private fun openPage(packageName: String = "app"): List<Long> {
        val installed = mutableListOf<Long>()
        scope.launch {
            state.collect { state ->
                val item = state.currentItem
                if (item is State.Success && ready.take(packageName, item)) {
                    installed += item.release.versionCode
                }
            }
        }
        return installed
    }

    private fun choose(release: Release) = ready.publish("app", release)

    @Test
    fun `a different page open at completion leaves the download for its own page`() {
        val other = openPage("other")
        choose(old)
        assertEquals(emptyList<Long>(), other)
        assertEquals(listOf(1L), openPage())
        assertEquals(emptyList<Long>(), openPage())
        ready.publish("other", new)
        assertEquals(listOf(2L), other)
    }

    @Test
    fun `a different page opened after completion leaves the download untouched`() {
        choose(old)
        assertEquals(emptyList<Long>(), openPage("other"))
        assertEquals(listOf(1L), openPage())
    }

    @Test
    fun `a chosen version is installed`() {
        val installed = openPage()
        choose(old)
        assertEquals(listOf(1L), installed)
    }

    @Test
    fun `another version installs only that version`() {
        val installed = openPage()
        choose(old)
        choose(new)
        assertEquals(listOf(1L, 2L), installed)
    }

    @Test
    fun `the same version can be chosen again`() {
        val installed = openPage()
        choose(old)
        choose(new)
        choose(old)
        choose(old)
        assertEquals(listOf(1L, 2L, 1L, 1L), installed)
    }

    @Test
    fun `a page opened later does not install again`() {
        openPage()
        choose(old)
        assertEquals(emptyList<Long>(), openPage())
    }

    @Test
    fun `a page leaves the install to the service`() {
        val installed = openPage()
        ready.publish("app", old, taken = true)
        assertEquals(emptyList<Long>(), installed)
        choose(new)
        assertEquals(listOf(2L), installed)
    }

    @Test
    fun `a finished download leaves the queue`() {
        state.value = DownloadState(queue = listOf("app", "other"))
        choose(old)
        assertEquals(listOf("other"), state.value.queue)
    }
}
