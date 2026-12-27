package com.looker.droidify.installer.installers.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionInventoryTest {
    private class Source : SessionSource {
        var boot = 5
        var recorded: Int? = null
        val entries = mutableListOf<OwnedSession>()
        val abandoned = mutableListOf<Int>()
        var refused: Int? = null
        var afterAbandon: (Int) -> Unit = {}

        override fun bootCount() = boot
        override fun lastBoot() = recorded
        override fun recordBoot(count: Int) {
            recorded = count
        }

        override fun sessions() = entries.toList()
        override fun abandon(id: Int) {
            if (id == refused) throw SecurityException()
            entries.removeAll { it.id == id }
            abandoned += id
            afterAbandon(id)
        }
    }

    private val source = Source()
    private val inventory = SessionInventory(source)
    private val first = OwnedSession(1, "example.a", active = false, ordinary = true)
    private val second = first.copy(id = 2, packageName = "example.b")

    @Test
    fun `first launch and process restart preserve previous sessions`() {
        source.entries += first
        inventory.initialize(beforeInstall = true)
        val restarted = SessionInventory(source)
        restarted.initialize()
        assertEquals(setOf(1), restarted.conflict("example.a")?.ids)
        assertTrue(source.abandoned.isEmpty())
    }

    @Test
    fun `a reboot clears all old standalone sessions including duplicate packages`() {
        source.recorded = 4
        source.entries += listOf(first, second, first.copy(id = 3), first.copy(id = 4, ordinary = false))
        inventory.initialize(bootBroadcast = true)
        assertEquals(listOf(1, 2, 3), source.abandoned)
        assertEquals(listOf(4), source.entries.map { it.id })
        assertTrue(inventory.isRetired(1))
    }

    @Test
    fun `first boot broadcast works even before opening the upgraded app`() {
        source.entries += first
        inventory.initialize()
        inventory.initialize(bootBroadcast = true)
        assertEquals(listOf(1), source.abandoned)
    }

    @Test
    fun `missed broadcast is handled before admission and a delayed broadcast is harmless`() {
        source.recorded = 4
        source.entries += first
        assertNull(inventory.conflict("example.a"))
        source.entries += second
        SessionInventory(source).initialize(bootBroadcast = true)
        assertEquals(listOf(1), source.abandoned)
        assertEquals(listOf(second), source.entries)
    }

    @Test
    fun `a refused cleanup is retried without touching new sessions`() {
        source.recorded = 4
        source.entries += first
        source.refused = 1
        inventory.initialize()
        assertFalse(inventory.isRetired(1))
        assertNull(inventory.conflict("example.b"))
        source.entries += second
        source.refused = null
        inventory.initialize()
        assertEquals(listOf(1), source.abandoned)
        assertEquals(listOf(second), source.entries)
    }

    @Test
    fun `only a manual retry clears interrupted sessions of the selected package`() {
        source.entries += listOf(first, second, first.copy(id = 3))
        val request = requireNotNull(inventory.conflict("example.a"))
        assertFalse(inventory.discardOnRetry(request, manualRetry = false))
        assertTrue(source.abandoned.isEmpty())
        assertTrue(inventory.discardOnRetry(request, manualRetry = true))
        assertEquals(listOf(second), source.entries)
        assertFalse(inventory.acceptConfirmation(1))
        assertNull(inventory.conflict("example.a"))
        assertFalse(inventory.discardOnRetry(request, manualRetry = true))
    }

    @Test
    fun `a newly appearing session protects the entire package before its creation callback`() {
        source.entries += first
        val request = requireNotNull(inventory.conflict("example.a"))
        source.entries += first.copy(id = 3)
        assertFalse(inventory.discardOnRetry(request, true))
        assertTrue(requireNotNull(inventory.conflict("example.a")).ids.isEmpty())
        assertTrue(source.abandoned.isEmpty())
    }

    @Test
    fun `active or protected sessions at startup are never candidates even if later idle`() {
        source.entries += listOf(first.copy(active = true), second.copy(ordinary = false))
        inventory.initialize(beforeInstall = true)
        source.entries[0] = first
        source.entries[1] = second
        for (name in listOf("example.a", "example.b")) {
            assertFalse(inventory.discardOnRetry(requireNotNull(inventory.conflict(name)), true))
        }
        assertTrue(source.abandoned.isEmpty())
    }

    @Test
    fun `activity protection or a new confirmation invalidates the retry`() {
        source.entries += first
        val request = requireNotNull(inventory.conflict("example.a"))
        source.entries[0] = first.copy(active = true)
        assertFalse(inventory.discardOnRetry(request, true))
        source.entries[0] = first.copy(ordinary = false)
        assertFalse(inventory.discardOnRetry(request, true))
        source.entries[0] = first
        assertTrue(inventory.acceptConfirmation(1))
        assertFalse(inventory.discardOnRetry(request, true))
        inventory.finished(1)
        assertFalse(inventory.discardOnRetry(request, true))
        assertTrue(source.abandoned.isEmpty())
    }

    @Test
    fun `confirmation arriving between two removals protects the remaining session`() {
        source.entries += listOf(first, first.copy(id = 3))
        val request = requireNotNull(inventory.conflict("example.a"))
        source.afterAbandon = { assertTrue(inventory.acceptConfirmation(3)) }
        assertFalse(inventory.discardOnRetry(request, true))
        assertEquals(listOf(1), source.abandoned)
        assertEquals(listOf(3), source.entries.map { it.id })
    }

    @Test
    fun `a refused retry leaves the original confirmation usable`() {
        source.entries += first
        source.refused = 1
        val request = requireNotNull(inventory.conflict("example.a"))
        val result = runCatching { inventory.discardOnRetry(request, true) }
        assertTrue(result.exceptionOrNull() is SecurityException)
        assertFalse(inventory.isRetired(1))
        assertTrue(inventory.acceptConfirmation(1))
        assertTrue(source.abandoned.isEmpty())
    }
}
