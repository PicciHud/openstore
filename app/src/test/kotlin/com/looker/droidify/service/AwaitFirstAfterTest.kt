package com.looker.droidify.service

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Waiting for the end of the periodic sync without missing a fast Finish (R-31). */
@OptIn(ExperimentalCoroutinesApi::class)
class AwaitFirstAfterTest {

    @Test
    fun `value emitted by start is received`() = runTest(UnconfinedTestDispatcher()) {
        val flow = MutableSharedFlow<String>()
        val result = flow.awaitFirstAfter(
            start = { launch { flow.emit("finish") } },
            predicate = { it == "finish" },
        )
        assertEquals("finish", result)
    }

    @Test
    fun `values not matching the predicate are skipped`() = runTest(UnconfinedTestDispatcher()) {
        val flow = MutableSharedFlow<String>()
        val result = flow.awaitFirstAfter(
            start = {
                launch {
                    flow.emit("syncing")
                    flow.emit("finish")
                }
            },
            predicate = { it == "finish" },
        )
        assertEquals("finish", result)
    }

    @Test
    fun `start runs once`() = runTest(UnconfinedTestDispatcher()) {
        val flow = MutableSharedFlow<String>()
        var starts = 0
        flow.awaitFirstAfter(
            start = {
                starts++
                launch { flow.emit("finish") }
            },
            predicate = { it == "finish" },
        )
        assertEquals(1, starts)
    }

    @Test
    fun `subscribing after start loses a fast value`() = runTest(UnconfinedTestDispatcher()) {
        // The old Job code: the sync could emit Finish before the collector subscribed.
        val flow = MutableSharedFlow<String>()
        launch { flow.emit("finish") }
        val waiting = async { flow.first { it == "finish" } }
        assertFalse(waiting.isCompleted)
        waiting.cancel()
        assertTrue(waiting.isCancelled)
    }
}
