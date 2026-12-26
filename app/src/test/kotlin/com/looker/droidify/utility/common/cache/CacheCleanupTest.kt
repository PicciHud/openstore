package com.looker.droidify.utility.common.cache

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CacheCleanupTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
    }

    @Test
    fun `unknown files and directories in cache dir are preserved`() = runTest {
        val unknownFile = File(context.cacheDir, "unknown.txt").apply { writeText("keep") }
        val unknownDir = File(context.cacheDir, "other_component").apply {
            mkdirs()
            File(this, "data.bin").writeText("keep")
        }

        Cache.cleanup(context)

        assertTrue(unknownFile.exists())
        assertTrue(File(unknownDir, "data.bin").exists())
    }

    @Test
    fun `known directories expire only old files`() = runTest {
        val releases = File(context.cacheDir, "releases").apply { mkdirs() }
        val old = File(releases, "old.apk").apply {
            writeText("x")
            setLastModified(System.currentTimeMillis() - 2 * 24 * 60 * 60 * 1000L)
        }
        val fresh = File(releases, "fresh.apk").apply { writeText("x") }

        Cache.cleanup(context)

        assertFalse(old.exists())
        assertTrue(fresh.exists())
    }

    @Test
    fun `a plain file where a cache directory is expected does not crash`() = runTest {
        val notADir = File(context.cacheDir, "partial").apply { writeText("not a dir") }

        Cache.cleanup(context)

        assertTrue(notADir.exists())
    }
}
