package com.looker.droidify.utility.common

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

/** One search per pause in typing (R-41). */
@OptIn(ExperimentalCoroutinesApi::class)
class DebouncerTest {

    @Test
    fun `only the last action within the delay runs`() = runTest {
        val debouncer = Debouncer(backgroundScope, 300)
        val runs = mutableListOf<String>()
        debouncer.submit { runs += "s" }
        advanceTimeBy(100)
        debouncer.submit { runs += "si" }
        advanceTimeBy(100)
        debouncer.submit { runs += "sig" }
        advanceTimeBy(299)
        runCurrent()
        assertEquals(emptyList<String>(), runs)
        advanceTimeBy(2)
        runCurrent()
        assertEquals(listOf("sig"), runs)
    }

    @Test
    fun `actions after a pause both run`() = runTest {
        val debouncer = Debouncer(backgroundScope, 300)
        val runs = mutableListOf<String>()
        debouncer.submit { runs += "a" }
        advanceTimeBy(400)
        debouncer.submit { runs += "b" }
        advanceTimeBy(400)
        runCurrent()
        assertEquals(listOf("a", "b"), runs)
    }

    @Test
    fun `now runs at once and drops the pending action`() = runTest {
        val debouncer = Debouncer(backgroundScope, 300)
        val runs = mutableListOf<String>()
        debouncer.submit { runs += "typed" }
        debouncer.now { runs += "cleared" }
        assertEquals(listOf("cleared"), runs)
        advanceTimeBy(1000)
        runCurrent()
        assertEquals(listOf("cleared"), runs)
    }
}
