package com.looker.droidify.service

import com.looker.droidify.model.Repository
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Choice of the next queued sync task (R-03). */
class NextSyncTaskTest {

    private fun repository(id: Long, enabled: Boolean = true) =
        Repository.newRepository("https://example.org/repo$id", "", "")
            .copy(id = id, enabled = enabled)

    private val repositories = mapOf(
        1L to repository(1),
        2L to repository(2, enabled = false),
        4L to repository(4),
    )

    private fun next(tasks: MutableList<Long>) = takeNextRunnableTask(tasks) { repositories[it] }

    @Test
    fun `first task with an enabled repository runs`() {
        val tasks = mutableListOf(1L, 4L)
        assertEquals(1L to repositories.getValue(1), next(tasks))
        assertEquals(listOf(4L), tasks)
    }

    @Test
    fun `disabled repository is skipped`() {
        val tasks = mutableListOf(2L, 4L)
        assertEquals(4L, next(tasks)?.first)
        assertTrue(tasks.isEmpty())
    }

    @Test
    fun `deleted repository is skipped`() {
        val tasks = mutableListOf(3L, 1L, 4L)
        assertEquals(1L, next(tasks)?.first)
        assertEquals(listOf(4L), tasks)
    }

    @Test
    fun `queue with no runnable task ends empty`() {
        val tasks = mutableListOf(2L, 3L)
        assertNull(next(tasks))
        assertTrue(tasks.isEmpty())
    }

    @Test
    fun `empty queue has no task`() {
        assertNull(next(mutableListOf()))
    }
}
