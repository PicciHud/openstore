package com.looker.droidify.service

import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressThrottleTest {

    private enum class Stage { DOWNLOAD, PROCESS }

    @Test
    fun `lets the first update and one per interval through`() {
        val throttle = ProgressThrottle<Stage>(intervalMillis = 100)
        val passed = (0L..250L step 10).filter { throttle.shouldEmit(Stage.DOWNLOAD, 1_000 + it) }
        assertEquals(listOf(0L, 100L, 200L), passed)
    }

    @Test
    fun `always lets a stage change through`() {
        val throttle = ProgressThrottle<Stage>(intervalMillis = 100)
        val results = listOf(
            throttle.shouldEmit(Stage.DOWNLOAD, 1_000),
            throttle.shouldEmit(Stage.DOWNLOAD, 1_010),
            throttle.shouldEmit(Stage.PROCESS, 1_020),
            throttle.shouldEmit(Stage.PROCESS, 1_030),
        )
        assertEquals(listOf(true, false, true, false), results)
    }

    @Test
    fun `lets the first update through even at time zero`() {
        val throttle = ProgressThrottle<Stage>(intervalMillis = 100)
        assertEquals(true, throttle.shouldEmit(Stage.DOWNLOAD, 0))
    }
}
