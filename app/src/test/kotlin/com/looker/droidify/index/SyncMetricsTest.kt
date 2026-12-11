package com.looker.droidify.index

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.test.assertEquals

class SyncMetricsTest {

    @Test
    fun `measure returns the block result`() {
        val metrics = SyncMetrics(repositoryId = 1)
        assertEquals(42, metrics.measure("parse") { 42 })
    }

    @Test
    fun `measure on a null receiver only runs the block`() {
        val metrics: SyncMetrics? = null
        var runs = 0
        assertEquals("ok", metrics.measure("parse") { runs++; "ok" })
        assertEquals(1, runs)
    }

    @Test
    fun `measure rethrows the block exception`() {
        val metrics = SyncMetrics(repositoryId = 1)
        assertThrows<IllegalStateException> {
            metrics.measure("commit") { error("boom") }
        }
    }

    @Test
    fun `logging and queue tracking never throw`() {
        val metrics = SyncMetrics(repositoryId = 1)
        metrics.add("download", 5_000_000)
        metrics.statusCode = 200
        metrics.bytes = 1024
        metrics.log("updated")
        SyncMetrics.queueFinished()
        SyncMetrics.queueTaskStarted()
        SyncMetrics.queueFinished()
    }
}
