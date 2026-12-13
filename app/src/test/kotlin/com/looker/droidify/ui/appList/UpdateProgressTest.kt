package com.looker.droidify.ui.appList

import com.looker.droidify.data.model.PackageName
import com.looker.droidify.installer.model.InstallState
import com.looker.droidify.network.DataSize
import com.looker.droidify.service.DownloadService.DownloadState
import com.looker.droidify.service.DownloadService.State
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateProgressTest {

    @Test
    fun `nothing in progress`() {
        val none = updateProgress(DownloadState(), emptyMap())
        assertEquals(emptyMap<String, UpdateProgress>(), none)
        assertNull(UpdatesActivity.of(emptyMap()))
    }

    @Test
    fun `current download, queue and installs`() {
        val download = DownloadState(
            currentItem = State.Downloading("a", DataSize(50), DataSize(200)),
            queue = listOf("b", ""),
        )
        val installs = mapOf(
            PackageName("c") to InstallState.Installing,
            PackageName("d") to InstallState.Pending,
            PackageName("e") to InstallState.Installed,
            PackageName("f") to InstallState.Failed,
        )
        val progress = updateProgress(download, installs)
        assertEquals(
            mapOf(
                "a" to UpdateProgress.Downloading(50, 200),
                "b" to UpdateProgress.Queued,
                "c" to UpdateProgress.Installing,
                "d" to UpdateProgress.Installing,
            ),
            progress,
        )
        assertEquals(25, (progress["a"] as UpdateProgress.Downloading).percent)
        assertEquals(
            UpdatesActivity(4, UpdateProgress.Downloading(50, 200)),
            UpdatesActivity.of(progress),
        )
    }

    @Test
    fun `connecting has no size yet`() {
        val download = DownloadState(currentItem = State.Connecting("a"))
        val progress = updateProgress(download, emptyMap())
        assertEquals(UpdateProgress.Downloading(0, null), progress["a"])
        assertNull((progress["a"] as UpdateProgress.Downloading).percent)
    }

    @Test
    fun `finished downloads are not in progress`() {
        val download = DownloadState(currentItem = State.Error("a"))
        assertEquals(emptyMap<String, UpdateProgress>(), updateProgress(download, emptyMap()))
    }
}
