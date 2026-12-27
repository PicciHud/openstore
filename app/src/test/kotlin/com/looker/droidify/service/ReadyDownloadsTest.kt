package com.looker.droidify.service

import com.looker.droidify.data.model.PackageName
import com.looker.droidify.installer.model.InstallItem
import com.looker.droidify.service.DownloadService.DownloadState
import com.looker.droidify.service.DownloadService.State
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The version that an app page installs is the one that the user chose. */
class ReadyDownloadsTest {

    private val old = "old.apk"
    private val new = "new.apk"

    private val state = MutableStateFlow(DownloadState())
    private val ready = ReadyDownloads(state)
    private val scope = CoroutineScope(Dispatchers.Unconfined)

    @After
    fun tearDown() = scope.cancel()

    /** The versions that an app page installs. It collects at once, as on the main thread. */
    private fun openPage(packageName: String = "app"): List<String> {
        val installed = mutableListOf<String>()
        scope.launch {
            state.collect { state ->
                val item = state.currentItem
                if (item is State.Success && ready.take(packageName, item)) {
                    installed += item.installItem.installFileName
                }
            }
        }
        return installed
    }

    private fun item(name: String, release: String) = InstallItem(PackageName(name), release)

    private fun choose(release: String) = ready.publish(item("app", release))

    @Test
    fun `a different page open at completion leaves the download for its own page`() {
        val other = openPage("other")
        choose(old)
        assertEquals(emptyList<String>(), other)
        assertEquals(listOf(old), openPage())
        assertEquals(emptyList<String>(), openPage())
        ready.publish(item("other", new))
        assertEquals(listOf(new), other)
    }

    @Test
    fun `a different page opened after completion leaves the download untouched`() {
        choose(old)
        assertEquals(emptyList<String>(), openPage("other"))
        assertEquals(listOf(old), openPage())
    }

    @Test
    fun `a chosen version is installed`() {
        val installed = openPage()
        choose(old)
        assertEquals(listOf(old), installed)
    }

    @Test
    fun `another version installs only that version`() {
        val installed = openPage()
        choose(old)
        choose(new)
        assertEquals(listOf(old, new), installed)
    }

    @Test
    fun `the same version can be chosen again`() {
        val installed = openPage()
        choose(old)
        choose(new)
        choose(old)
        choose(old)
        assertEquals(listOf(old, new, old, old), installed)
    }

    @Test
    fun `a page opened later does not install again`() {
        openPage()
        choose(old)
        assertEquals(emptyList<String>(), openPage())
    }

    @Test
    fun `a page leaves the install to the service`() {
        val installed = openPage()
        ready.publish(item("app", old), taken = true)
        assertEquals(emptyList<String>(), installed)
        choose(new)
        assertEquals(listOf(new), installed)
    }

    @Test
    fun `a delayed page cannot take an older success after another download`() {
        choose(old)
        val earlier = state.value.currentItem as State.Success
        choose(new)
        assertFalse(ready.take("app", earlier))
        assertTrue(ready.take("app", state.value.currentItem as State.Success))
    }

    @Test
    fun `a finished download leaves the queue`() {
        state.value = DownloadState(queue = listOf("app", "other"))
        choose(old)
        assertEquals(listOf("other"), state.value.queue)
    }
}
