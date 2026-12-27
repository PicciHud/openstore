package com.looker.droidify.service

import com.looker.droidify.service.DownloadService.DownloadState
import com.looker.droidify.service.DownloadService.State
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DownloadQueueTest {

    private data class Task(val name: String, val version: Int = 1)

    @Test
    fun `cancel and retry waits for the previous writer to close before advancing`() = runTest {
        val closed = CompletableDeferred<Unit>()
        val events = mutableListOf<String>()
        val queue = DownloadQueue(this, Task::name, { events += "idle" }) { task ->
            events += task.name
            if (task == Task("a")) {
                try {
                    awaitCancellation()
                } finally {
                    withContext(NonCancellable) {
                        closed.await()
                        events += "closed"
                    }
                }
            }
        }

        queue.enqueue(Task("a"))
        runCurrent()
        assertTrue(queue.cancel("a"))
        queue.enqueue(Task("b"))
        queue.enqueue(Task("a", 2))
        runCurrent()
        assertEquals(listOf("a"), events)
        closed.complete(Unit)
        runCurrent()
        assertEquals(listOf("a", "closed", "b", "a", "idle"), events)
        assertNull(queue.current)
    }

    @Test
    fun `replacing an active download and a waiting version runs only the latest retry`() = runTest {
        val started = mutableListOf<Task>()
        val queue = DownloadQueue(this, Task::name, {}) { task ->
            started += task
            if (task.version == 1) awaitCancellation()
        }
        queue.enqueue(Task("a"))
        runCurrent()
        queue.enqueue(Task("a", 2))
        queue.enqueue(Task("a", 3))
        runCurrent()
        assertEquals(listOf(Task("a"), Task("a", 3)), started)
        assertNull(queue.current)
    }

    @Test
    fun `cancel before dispatch advances once and skips cancelled waiting tasks`() = runTest {
        val events = mutableListOf<String>()
        val queue = DownloadQueue(this, Task::name, { events += "idle" }) { events += it.name }
        queue.enqueue(Task("a"))
        queue.enqueue(Task("b"))
        queue.enqueue(Task("c"))
        assertTrue(queue.cancel("b"))
        assertFalse(queue.cancel("b"))
        assertTrue(queue.cancel("a"))
        runCurrent()
        assertEquals(listOf("c", "idle"), events)
    }

    @Test
    fun `cancel all never starts a waiting download`() = runTest {
        val queue = DownloadQueue(this, Task::name, {}) {
            assertEquals("a", it.name)
            awaitCancellation()
        }
        queue.enqueue(Task("a"))
        queue.enqueue(Task("b"))
        runCurrent()
        queue.cancelAll()
        runCurrent()
        assertNull(queue.current)
    }

    @Test
    fun `cancelling a queued package preserves the active download`() {
        val active = DownloadState(State.Connecting("a"))
        assertEquals(active, active.queued("b").cancelled("b"))
    }

    @Test
    fun `a queued retry clears stale completion and appears only once`() {
        val retry = DownloadState(State.Cancel("a")).queued("a").queued("a")
        assertFalse(retry.isComplete("a"))
        assertEquals(listOf("a"), retry.queue)
    }
}
