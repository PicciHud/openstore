package com.looker.droidify.service

import com.looker.droidify.index.RepositoryUpdater.Stage
import com.looker.droidify.network.DataSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Progress of a repository sync, for the bar under the toolbar. */
class SyncStateTest {

    @Test
    fun `unknown while connecting and for a download without a size`() {
        assertNull(SyncService.State.Connecting("Repo").percent)
        assertNull(syncing(Stage.DOWNLOAD, read = 500, total = null).percent)
        assertNull(syncing(Stage.DOWNLOAD, read = 500, total = 0).percent)
    }

    @Test
    fun `the download takes the first 40 percent, then each stage has its own value`() {
        assertEquals(0, syncing(Stage.DOWNLOAD, read = 0, total = 1000).percent)
        assertEquals(20, syncing(Stage.DOWNLOAD, read = 500, total = 1000).percent)
        assertEquals(40, syncing(Stage.DOWNLOAD, read = 1000, total = 1000).percent)
        assertEquals(50, syncing(Stage.PROCESS, read = 1, total = null).percent)
        assertEquals(75, syncing(Stage.MERGE, read = 1, total = 10).percent)
        assertEquals(90, syncing(Stage.COMMIT, read = 0, total = null).percent)
    }

    private fun syncing(stage: Stage, read: Long, total: Long?) = SyncService.State.Syncing(
        appName = "Repo",
        stage = stage,
        read = DataSize(read),
        total = total?.let { DataSize(it) },
    )
}
