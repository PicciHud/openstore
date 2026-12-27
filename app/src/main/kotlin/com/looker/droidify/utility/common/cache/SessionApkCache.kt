package com.looker.droidify.utility.common.cache

import android.content.Context
import android.provider.Settings
import com.looker.droidify.network.validation.FileValidator
import com.looker.droidify.network.validation.ValidationResult
import java.io.File
import java.io.IOException

/** Only complete, validated APKs go here. Changing the boot count invalidates every old
 * entry immediately, even before the cleanup worker has had a chance to remove it. */
internal class SessionApkCache(cacheDir: File, bootCount: Int) {
    private val directory = File(cacheDir, "session-apks")
    private val prefix = "boot-$bootCount-"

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
            if (file.isFile && !file.name.startsWith(prefix) && entry.matches(file.name)) {
                file.delete()
            }
        }
    }

    companion object {
        private val entry = Regex("boot-[0-9]+-[A-Za-z0-9._+=-]+[.]apk")

        fun clean(context: Context) {
            val boot = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
            if (boot >= 0) SessionApkCache(context.cacheDir, boot).cleanPreviousBoots()
        }

        suspend fun reusable(file: File, validator: FileValidator): Boolean = try {
            file.isFile && validator.validate(file) == ValidationResult.Valid
        } catch (_: IOException) {
            // Android can evict a cached file at any time.
            false
        }

        fun current(context: Context) = SessionApkCache(
            context.cacheDir,
            Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT),
        )
    }
}
