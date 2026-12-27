package com.looker.droidify.compose.settings.components

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsSheetDismissalTest {
    @Test
    fun `rotation during hide preserves one confirmation and a closed sheet`() = runTest {
        val dismissal = SettingsSheetDismissal()
        val events = mutableListOf<String>()
        fun confirm() = dismissal.close(
            scope = backgroundScope,
            onDismiss = { events.add("closed") },
            onConfirm = { events.add("confirmed") },
        ) {
            events.add("hiding")
            awaitCancellation()
        }

        confirm()
        assertEquals(listOf("closed", "confirmed"), events)
        runCurrent()
        assertTrue(dismissal.closing)
        confirm()
        backgroundScope.cancel()
        runCurrent()
        assertFalse(dismissal.closing)
        assertEquals(listOf("closed", "confirmed", "hiding"), events)
    }

    @Test
    fun `cancel closes without writing and a later opening accepts a choice`() = runTest {
        val dismissal = SettingsSheetDismissal()
        var visible = true
        var value = "original"
        dismissal.close(this, { visible = false }, {}) {}
        runCurrent()
        assertFalse(visible)
        assertEquals("original", value)
        visible = true
        dismissal.close(this, { visible = false }, { value = "new" }) {}
        runCurrent()
        assertFalse(visible)
        assertEquals("new", value)
    }
}
