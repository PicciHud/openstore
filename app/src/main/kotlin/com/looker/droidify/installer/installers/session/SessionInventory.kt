package com.looker.droidify.installer.installers.session

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.util.AtomicFile
import java.io.File
import java.util.concurrent.ConcurrentHashMap

internal data class OwnedSession(
    val id: Int,
    val packageName: String?,
    val active: Boolean,
    val ordinary: Boolean,
)

internal data class SessionConflict(val packageName: String, val ids: Set<Int>)

/** Only the last observed device boot is durable. No APK, session or intent is persisted. */
internal interface SessionSource {
    fun bootCount(): Int
    fun lastBoot(): Int?
    fun recordBoot(count: Int)
    fun sessions(): List<OwnedSession>
    fun abandon(id: Int)
}

internal class AndroidSessionSource(private val context: Context) : SessionSource {
    private val marker by lazy { AtomicFile(File(context.noBackupFilesDir, "installer-boot")) }
    private val installer get() = context.packageManager.packageInstaller

    override fun bootCount(): Int =
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT)

    override fun lastBoot(): Int? = try {
        marker.readFully().decodeToString().toIntOrNull()
    } catch (_: java.io.FileNotFoundException) {
        null
    }

    override fun recordBoot(count: Int) {
        val output = marker.startWrite()
        try {
            output.write(count.toString().encodeToByteArray())
            marker.finishWrite(output)
        } catch (e: Exception) {
            marker.failWrite(output)
            throw e
        }
    }

    override fun sessions(): List<OwnedSession> = installer.mySessions.map { info ->
        val standalone = Build.VERSION.SDK_INT < 29 ||
            (!info.isStaged && !info.isMultiPackage && info.parentSessionId == -1)
        OwnedSession(
            info.sessionId,
            info.appPackageName,
            info.isActive,
            standalone && (Build.VERSION.SDK_INT < 35 || !info.isUnarchival),
        )
    }

    override fun abandon(id: Int) = installer.abandonSession(id)
}

/** Called on IO. Serialize a delayed boot broadcast, process startup and admission checks. */
internal class SessionInventory(
    private val source: SessionSource,
    private val onCleanupError: (Exception) -> Unit = {},
) {
    private var initialized = false
    private val retry = mutableSetOf<Int>()
    private val live = ConcurrentHashMap.newKeySet<Int>()
    private val retired = ConcurrentHashMap.newKeySet<Int>()
    private val downloads = ConcurrentHashMap<String, String>()

    fun created(id: Int) {
        retired.remove(id)
        live.add(id)
    }

    fun finished(id: Int) {
        live.remove(id)
    }

    fun isRetired(id: Int) = id in retired

    fun downloaded(packageName: String, file: String) {
        downloads[packageName] = file
    }

    fun forgetDownload(packageName: String) {
        downloads.remove(packageName)
    }

    fun hasDownload(packageName: String, file: String) = downloads[packageName] == file

    fun claimDownload(packageName: String, file: String) = downloads.remove(packageName, file)

    @Synchronized
    fun initialize(bootBroadcast: Boolean = false, beforeInstall: Boolean = false) {
        if (!initialized) {
            val current = source.bootCount()
            val previous = source.lastBoot()
            // An upgrade or process restart is not proof of a reboot.
            if (previous == null && !bootBroadcast && !beforeInstall) return
            if (previous != current) {
                if (previous != null || bootBroadcast) {
                    source.sessions().filter { it.ordinary && it.id !in live }.mapTo(retry) { it.id }
                    cleanPreviousBoot()
                }
                source.recordBoot(current)
                check(source.lastBoot() == current) { "Could not record device boot" }
            }
            initialized = true
        } else if (retry.isNotEmpty()) {
            cleanPreviousBoot()
        }
    }

    // Only retry IDs seen at the boot boundary. One rejection must not block other packages.
    private fun cleanPreviousBoot() {
        if (retry.isEmpty()) return
        val remaining = source.sessions().filter { it.ordinary && it.id !in live }
        retry.retainAll(remaining.map { it.id }.toSet())
        for (id in retry.toList()) {
            try {
                abandon(id)
                retry.remove(id)
            } catch (e: Exception) {
                onCleanupError(e)
            }
        }
    }

    @Synchronized
    fun conflict(packageName: String): SessionConflict? {
        initialize(beforeInstall = true)
        val matching = source.sessions().filter { it.packageName == packageName }
        if (matching.isEmpty()) return null
        // Empty IDs mean busy or protected. No consent can override those checks.
        val removable = matching.all { it.ordinary && !it.active && it.id !in live }
        return SessionConflict(packageName, if (removable) matching.map { it.id }.toSet() else emptySet())
    }

    @Synchronized
    fun discard(request: SessionConflict): Boolean {
        if (request.ids.isEmpty() || conflict(request.packageName) != request) return false
        for (id in request.ids) {
            val current = conflict(request.packageName) ?: break
            if (id !in current.ids || !request.ids.containsAll(current.ids)) return false
            abandon(id)
        }
        return conflict(request.packageName) == null
    }

    private fun abandon(id: Int) {
        retired.add(id)
        try {
            source.abandon(id)
        } catch (e: Exception) {
            retired.remove(id)
            throw e
        }
    }
}
