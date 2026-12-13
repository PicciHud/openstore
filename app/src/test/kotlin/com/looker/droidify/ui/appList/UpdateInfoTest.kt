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
    fun `shows the downloaded and the total size while downloading`() {
        assertEquals(
            "0.27.6 → 0.28.0 · 7.8 MB / 12.0 MB",
            info.downloadLine("0.27.6", (7.8 * 1024 * 1024).toLong(), 12L * 1024 * 1024),
        )
    }

    @Test
    fun `new permissions are those the installed version does not request`() {
        assertEquals(
            listOf("android.permission.CAMERA"),
            newPermissions(
                listOf("android.permission.INTERNET", "android.permission.CAMERA"),
                setOf("android.permission.INTERNET"),
            ),
        )
    }

    @Test
    fun `no new permissions when the release asks for the same or fewer`() {
        assertEquals(
            emptyList<String>(),
            newPermissions(listOf("android.permission.INTERNET"), setOf("android.permission.INTERNET", "android.permission.CAMERA")),
        )
    }

    @Test
    fun `a repeated permission is listed once`() {
        assertEquals(
            listOf("android.permission.CAMERA"),
            newPermissions(listOf("android.permission.CAMERA", "android.permission.CAMERA"), emptySet()),
        )
    }

    @Test
    fun `leaves out an unknown size`() {
        assertEquals("1 → 2", UpdateInfo("2", 0, "").versionLine("1"))
    }
}
