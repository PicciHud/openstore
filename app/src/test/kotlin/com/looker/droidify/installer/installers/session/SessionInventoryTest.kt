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
    fun `same boot needs explicit consent for the exact sessions of one package`() {
        source.entries += listOf(first, second)
        val consent = requireNotNull(inventory.conflict("example.a"))
        source.entries += first.copy(id = 3)
        assertFalse(inventory.discard(consent))
        assertTrue(source.abandoned.isEmpty())
        assertTrue(inventory.discard(requireNotNull(inventory.conflict("example.a"))))
        assertEquals(listOf(second), source.entries)
        assertFalse(inventory.discard(consent))
    }

    @Test
    fun `new activity or a live confirmation invalidates a previous choice`() {
        source.entries += first
        val consent = requireNotNull(inventory.conflict("example.a"))
        inventory.created(1)
        assertFalse(inventory.discard(consent))
        inventory.finished(1)
        source.entries[0] = first.copy(active = true)
        assertFalse(inventory.discard(consent))
        source.entries[0] = first.copy(ordinary = false)
        assertFalse(inventory.discard(consent))
        assertTrue(source.abandoned.isEmpty())
    }

    @Test
    fun `each verification grants a single install attempt in its process`() {
        inventory.downloaded("example.a", "new.apk")
        assertFalse(inventory.claimDownload("example.b", "new.apk"))
        assertFalse(inventory.claimDownload("example.a", "old.apk"))
        assertFalse(SessionInventory(source).claimDownload("example.a", "new.apk"))
        assertTrue(inventory.claimDownload("example.a", "new.apk"))
        assertFalse(inventory.claimDownload("example.a", "new.apk"))
        inventory.downloaded("example.a", "new.apk")
        inventory.forgetDownload("example.a")
        assertFalse(inventory.claimDownload("example.a", "new.apk"))
    }
}
