package com.looker.droidify.ui.appList

import org.junit.Assert.assertEquals
import org.junit.Test

class UpdateInfoTest {

    private val info = UpdateInfo(newVersion = "0.28.0", size = 12L * 1024 * 1024, whatsNew = "")

    @Test
    fun `shows the installed and the new version with the size`() {
        assertEquals("0.27.6 → 0.28.0 · 12.0 MB", info.versionLine("0.27.6"))
    }

    @Test
    fun `shows only the new version when the installed one is unknown or the same`() {
        assertEquals("0.28.0 · 12.0 MB", info.versionLine(""))
        assertEquals("0.28.0 · 12.0 MB", info.versionLine("0.28.0"))
    }

    @Test
    fun `leaves out an unknown size`() {
        assertEquals("1 → 2", UpdateInfo("2", 0, "").versionLine("1"))
    }
}
