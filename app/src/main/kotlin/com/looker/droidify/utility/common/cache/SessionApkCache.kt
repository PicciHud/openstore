package com.looker.droidify.utility.common.cache

import android.content.Context
import com.looker.droidify.network.validation.FileValidator
import com.looker.droidify.network.validation.ValidationResult
import com.looker.droidify.utility.common.extension.deviceBootCount
import java.io.File
import java.io.IOException

/** Only complete, validated APKs go here. Changing the boot count invalidates every old
 * entry immediately, even before the cleanup worker has had a chance to remove it. */
internal class SessionApkCache(cacheDir: File, bootCount: Int) {
    private val directory = File(cacheDir, "session-apks")
    private val prefix = "$BOOT_PREFIX$bootCount-"

    init {
        require(bootCount >= 0)
    }

    fun file(name: String): File {
        require(Cache.isReleaseFileName(name))
        if (!directory.isDirectory && !directory.mkdirs() && !directory.isDirectory) {
            throw IOException("Cannot create the Session APK cache")
        }
        return File(directory, prefix + name)
    }

    fun cleanPreviousBoots() {
        directory.listFiles()?.forEach { file ->
            if (file.name.startsWith(prefix)) return@forEach
            val name = entry.matchEntire(file.name)?.groupValues?.get(1) ?: return@forEach
            if (Cache.isReleaseFileName(name) && file.isFile) {
                file.delete()
            }
        }
    }

    companion object {
        private const val BOOT_PREFIX = "boot-"
        private val entry = Regex("${BOOT_PREFIX}[0-9]+-(.+)")

        fun clean(context: Context) {
            try {
                current(context).cleanPreviousBoots()
            } catch (_: IOException) {
                // Leave all boots alone if Android cannot identify the current one.
            }
        }

        suspend fun reusable(file: File, validator: FileValidator): Boolean = try {
            file.isFile && validator.validate(file) == ValidationResult.Valid
        } catch (_: IOException) {
            // Android can evict a cached file at any time.
            false
        }

        fun current(context: Context) = SessionApkCache(
            context.cacheDir,
            context.deviceBootCount(),
        )
    }
}
