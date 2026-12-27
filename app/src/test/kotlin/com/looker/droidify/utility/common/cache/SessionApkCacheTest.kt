package com.looker.droidify.utility.common.cache

import com.looker.droidify.network.validation.FileValidator
import com.looker.droidify.network.validation.ValidationResult
import java.io.File
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SessionApkCacheTest {
    @get:Rule val folder = TemporaryFolder()

    private val validator = object : FileValidator {
        override suspend fun validate(file: File): ValidationResult =
            if (file.readText() == "verified") ValidationResult.Valid
            else ValidationResult.Invalid("invalid")
    }

    @Test
    fun `process restart and age do not invalidate a verified APK during the same boot`() = runTest {
        val apk = SessionApkCache(folder.root, 7).file("release.apk")
        apk.writeText("verified")
        apk.setLastModified(1_000L)
        val restarted = SessionApkCache(folder.root, 7)
        restarted.cleanPreviousBoots()
        assertTrue(SessionApkCache.reusable(restarted.file("release.apk"), validator))
        assertFalse(SessionApkCache.reusable(restarted.file("other.apk"), validator))
    }

    @Test
    fun `reboot invalidates before cleanup and only previous boot APKs are removed`() = runTest {
        val old = SessionApkCache(folder.root, 7).file("release.apk")
        old.writeText("verified")
        val unrelated = File(old.parentFile, "notes.txt").apply { writeText("keep") }
        val unknown = File(old.parentFile, "boot-7-invalid name.apk").apply { writeText("keep") }
        val rebooted = SessionApkCache(folder.root, 70)
        val fresh = rebooted.file("release.apk")
        assertFalse(SessionApkCache.reusable(fresh, validator))
        assertTrue(old.exists())
        fresh.writeText("verified")
        rebooted.cleanPreviousBoots()
        assertFalse(old.exists())
        assertEquals("keep", unrelated.readText())
        assertTrue(SessionApkCache.reusable(fresh, validator))
    }

    @Test
    fun `invalid or evicted APKs require a new download`() = runTest {
        val apk = SessionApkCache(folder.root, 7).file("release.apk")
        apk.writeText("corrupted")
        assertFalse(SessionApkCache.reusable(apk, validator))
        val evicted = object : FileValidator {
            override suspend fun validate(file: File): ValidationResult = throw IOException()
        }
        assertFalse(SessionApkCache.reusable(apk, evicted))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `reject paths outside the cache`() {
        SessionApkCache(folder.root, 7).file("../release.apk")
    }
}
