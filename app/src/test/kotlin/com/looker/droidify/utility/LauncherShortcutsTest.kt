package com.looker.droidify.utility

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LauncherShortcutsTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val manager = context.getSystemService(ShortcutManager::class.java)!!

    @Before
    fun resetShortcuts() {
        manager.dynamicShortcuts = emptyList()
    }

    @Test
    fun `absent shortcuts are published`() {
        val publisher = ShortcutPublisher(manager)

        publisher.ensurePublished(context)

        assertEquals(1, publisher.publications)
        assertEquals(listOf("search", "updates"), manager.dynamicShortcuts.map { it.id })
    }

    @Test
    fun `identical shortcuts are left untouched`() {
        ShortcutPublisher(manager).ensurePublished(context)
        val secondRun = ShortcutPublisher(manager)

        secondRun.ensurePublished(context)

        assertEquals(0, secondRun.publications)
        assertEquals(listOf("search", "updates"), manager.dynamicShortcuts.map { it.id })
    }

    @Test
    fun `a dismissed shortcut is published again`() {
        ShortcutPublisher(manager).ensurePublished(context)
        manager.dynamicShortcuts = manager.dynamicShortcuts.drop(1)
        val secondRun = ShortcutPublisher(manager)

        secondRun.ensurePublished(context)

        assertEquals(1, secondRun.publications)
        assertEquals(listOf("search", "updates"), manager.dynamicShortcuts.map { it.id })
    }

    @Test
    fun `a foreign shortcut is ignored and left in place`() {
        ShortcutPublisher(manager).ensurePublished(context)
        manager.addDynamicShortcuts(listOf(foreignShortcut()))
        val secondRun = ShortcutPublisher(manager)

        secondRun.ensurePublished(context)

        assertEquals(0, secondRun.publications)
        assertEquals(
            setOf("search", "updates", "foreign"),
            manager.dynamicShortcuts.map { it.id }.toSet(),
        )
    }

    @Test
    fun `publishing over a foreign shortcut preserves it`() {
        manager.dynamicShortcuts = listOf(foreignShortcut())
        val publisher = ShortcutPublisher(manager)

        publisher.ensurePublished(context)

        assertEquals(1, publisher.publications)
        assertEquals(
            setOf("foreign", "search", "updates"),
            manager.dynamicShortcuts.map { it.id }.toSet(),
        )
    }

    /** A shortcut published by something else in this package, like LeakCanary in debug. */
    private fun foreignShortcut(): ShortcutInfo = ShortcutInfo.Builder(context, "foreign")
        .setShortLabel("Other")
        .setIntent(Intent("com.looker.droidify.utility.FOREIGN"))
        .build()

    @Test
    fun `shortcut icons are resources, not drawn bitmaps`() {
        desiredConfigs(context).forEach { config ->
            assertEquals(Icon.TYPE_RESOURCE, config.buildIcon(context).type)
        }
    }

    @Test
    fun `the published shortcuts read back as the current configuration`() {
        ShortcutPublisher(manager).ensurePublished(context)

        val readBack = manager.dynamicShortcuts.map { it.toConfig() }
        val desired = desiredConfigs(context)

        assertEquals(desired, readBack)
        assertFalse(needsPublication(readBack, desired))
    }

    @Test
    fun `a new icon generation needs publication`() {
        val current = desiredConfigs(context)
        val previousGeneration = current.map { it.copy(iconMarker = "openstore.icon.v0") }

        assertTrue(needsPublication(previousGeneration, current))
        assertFalse(needsPublication(current, current))
    }

    @Test
    fun `missing, relabeled or reconfigured shortcuts need publication`() {
        val desired = desiredConfigs(context)

        assertTrue(needsPublication(emptyList(), desired))
        assertTrue(needsPublication(desired.drop(1), desired))
        assertTrue(needsPublication(desired.map { it.copy(shortLabel = it.shortLabel + "x") }, desired))
        assertTrue(needsPublication(desired.map { it.copy(longLabel = it.longLabel + "x") }, desired))
        assertTrue(needsPublication(desired.map { it.copy(action = it.action + "x") }, desired))
        assertTrue(needsPublication(desired.map { it.copy(className = null) }, desired))
        assertTrue(needsPublication(desired.map { it.copy(checkUpdates = !it.checkUpdates) }, desired))
        assertTrue(needsPublication(desired.map { it.copy(iconMarker = null) }, desired))
        assertFalse(needsPublication(desired, desired))
    }
}
