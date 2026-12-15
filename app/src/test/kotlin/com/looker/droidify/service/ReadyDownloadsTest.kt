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
    private fun openPage(): List<Long> {
        val installed = mutableListOf<Long>()
        scope.launch {
            state.collect { state ->
                val item = state.currentItem
                if (item is State.Success) installed += item.release.versionCode
            }
        }
        return installed
    }

    private fun choose(release: Release) = ready.publish("app", release)

    @Test
    fun `a chosen version is installed`() {
        val installed = openPage()
        choose(old)
        assertEquals(listOf(1L), installed)
    }

    // Current behavior, wrong: the previous version comes first and the installer drops the next.
    @Test
    fun `another version installs the previous one first`() {
        val installed = openPage()
        choose(old)
        choose(new)
        assertEquals(listOf(1L, 1L, 2L), installed)
    }

    // Current behavior, wrong: the page is built again on rotation.
    @Test
    fun `a page opened later installs again`() {
        openPage()
        choose(old)
        assertEquals(listOf(1L), openPage())
    }
}
