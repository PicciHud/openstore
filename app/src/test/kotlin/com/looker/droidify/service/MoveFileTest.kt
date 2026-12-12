package com.looker.droidify.service

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Moving a validated download into the release cache (R-14). */
class MoveFileTest {

    @TempDir
    lateinit var dir: File

    @Test
    fun `file is moved`() {
        val source = File(dir, "download.tmp").apply { writeText("apk") }
        val destination = File(dir, "app_1.apk")
        assertTrue(moveFile(source, destination))
        assertFalse(source.exists())
        assertEquals("apk", destination.readText())
    }

    @Test
    fun `existing release file is replaced`() {
        val source = File(dir, "download.tmp").apply { writeText("new") }
        val destination = File(dir, "app_1.apk").apply { writeText("old") }
        assertTrue(moveFile(source, destination))
        assertEquals("new", destination.readText())
    }

    @Test
    fun `missing download is reported`() {
        val source = File(dir, "missing.tmp")
        val destination = File(dir, "app_1.apk")
        assertFalse(moveFile(source, destination))
        assertFalse(destination.exists())
    }

    @Test
    fun `destination that cannot be replaced is reported`() {
        val source = File(dir, "download.tmp").apply { writeText("apk") }
        // A non-empty directory can be neither renamed over nor deleted.
        val destination = File(dir, "app_1.apk").apply { mkdir() }
        File(destination, "child").writeText("x")
        assertFalse(moveFile(source, destination))
        assertTrue(source.exists())
    }
}
