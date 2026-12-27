package com.looker.droidify.installer.installers.session

import android.content.Context
import android.os.Build
import android.util.AtomicFile
import com.looker.droidify.utility.common.extension.deviceBootCount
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

    override fun bootCount(): Int = context.deviceBootCount()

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
        val standalone = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            (!info.isStaged && !info.isMultiPackage && info.parentSessionId == -1)
        OwnedSession(
            info.sessionId,
            info.appPackageName,
            info.isActive,
            standalone && (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM || !info.isUnarchival),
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
    // A session created between Android's createSession and our callback must never qualify.
    private val interrupted = ConcurrentHashMap<Int, String>()

    fun created(id: Int) {
        synchronized(live) {
            retired.remove(id)
            interrupted.remove(id)
            live.add(id)
        }
    }

    // Main-thread callbacks and IO cleanup claim the ID under the same short lock.
    fun acceptConfirmation(id: Int): Boolean = synchronized(live) {
        if (id in retired) return false
        interrupted.remove(id)
        live.add(id)
        true
    }

    fun finished(id: Int) {
        synchronized(live) {
            interrupted.remove(id)
            live.remove(id)
        }
    }

    fun isRetired(id: Int) = id in retired

    @Synchronized
    fun initialize(bootBroadcast: Boolean = false, beforeInstall: Boolean = false) {
        if (initialized) {
            cleanPreviousBoot()
            return
        }
        val current = source.bootCount()
        val previous = source.lastBoot()
        // An upgrade or process restart is not proof of a reboot.
        if (previous == null && !bootBroadcast && !beforeInstall) return
        val rebooted = previous != current && (previous != null || bootBroadcast)
        for (session in source.sessions()) {
            if (!session.ordinary) continue
            synchronized(live) {
                if (session.id !in live) {
                    if (rebooted) retry.add(session.id)
                    else if (!session.active && session.packageName != null) {
                        interrupted[session.id] = session.packageName
                    }
                }
            }
        }
        cleanPreviousBoot()
        if (previous != current) {
            source.recordBoot(current)
            check(source.lastBoot() == current) { "Could not record device boot" }
        }
        initialized = true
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
        // A mixed set is unsafe even if one of the sessions is interrupted.
        val removable = matching.all {
            it.ordinary && !it.active && it.id !in live && interrupted[it.id] == packageName
        }
        return SessionConflict(packageName, if (removable) matching.map { it.id }.toSet() else emptySet())
    }

    @Synchronized
    fun discardOnRetry(request: SessionConflict, manualRetry: Boolean): Boolean {
        if (!manualRetry || request.ids.isEmpty()) return false
        val remaining = request.ids.toMutableSet()
        for (id in request.ids) {
            if (conflict(request.packageName)?.ids != remaining) return false
            remaining.remove(id)
            if (!abandon(id, request.packageName)) return false
            interrupted.remove(id)
        }
        return conflict(request.packageName) == null
    }

    private fun abandon(id: Int, expectedPackage: String? = null): Boolean {
        synchronized(live) {
            if (id in live || (expectedPackage != null && interrupted[id] != expectedPackage)) return false
            retired.add(id)
        }
        try {
            source.abandon(id)
            return true
        } catch (e: Exception) {
            retired.remove(id)
            throw e
        }
    }
}
