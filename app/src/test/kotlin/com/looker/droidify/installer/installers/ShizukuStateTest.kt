package com.looker.droidify.installer.installers

import com.looker.droidify.datastore.model.InstallerType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShizukuStateTest {

    @Test
    fun `no check when nothing is wrong`() {
        assertFalse(ShizukuState(isNotInstalled = false, isNotGranted = false, isNotAlive = false).check)
    }

    @Test
    fun `check when Shizuku is not installed, not running or not granted`() {
        assertTrue(ShizukuState(isNotInstalled = true, isNotGranted = false, isNotAlive = false).check)
        assertTrue(ShizukuState(isNotInstalled = false, isNotGranted = true, isNotAlive = false).check)
        assertTrue(ShizukuState(isNotInstalled = false, isNotGranted = false, isNotAlive = true).check)
    }

    @Test
    fun `automatic updates run with every other installer`() {
        for (type in InstallerType.entries) {
            if (type == InstallerType.SHIZUKU) continue
            assertFalse(shizukuBlocksAutoUpdate(type, isAlive = false, isGranted = false, suiAvailable = false))
        }
    }

    @Test
    fun `automatic updates run when Shizuku is ready or Sui is available`() {
        assertFalse(shizukuBlocksAutoUpdate(InstallerType.SHIZUKU, isAlive = true, isGranted = true, suiAvailable = false))
        assertFalse(shizukuBlocksAutoUpdate(InstallerType.SHIZUKU, isAlive = false, isGranted = false, suiAvailable = true))
    }

    @Test
    fun `automatic updates stop when Shizuku is not running or not granted`() {
        assertTrue(shizukuBlocksAutoUpdate(InstallerType.SHIZUKU, isAlive = false, isGranted = false, suiAvailable = false))
        assertTrue(shizukuBlocksAutoUpdate(InstallerType.SHIZUKU, isAlive = false, isGranted = true, suiAvailable = false))
        assertTrue(shizukuBlocksAutoUpdate(InstallerType.SHIZUKU, isAlive = true, isGranted = false, suiAvailable = false))
    }
}
