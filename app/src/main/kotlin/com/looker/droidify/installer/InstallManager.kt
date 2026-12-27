package com.looker.droidify.installer

import android.content.Context
import android.util.Log
import com.looker.droidify.data.model.PackageName
import com.looker.droidify.database.Database
import com.looker.droidify.datastore.Settings
import com.looker.droidify.datastore.SettingsRepository
import com.looker.droidify.datastore.model.InstallerType
import com.looker.droidify.installer.installers.Installer
import com.looker.droidify.installer.installers.root.RootInstaller
import com.looker.droidify.installer.installers.session.AndroidSessionSource
import com.looker.droidify.installer.installers.session.InstallConfirmations
import com.looker.droidify.installer.installers.session.SessionConflict
import com.looker.droidify.installer.installers.session.SessionInstaller
import com.looker.droidify.installer.installers.session.SessionInventory
import com.looker.droidify.installer.installers.shizuku.ShizukuInstaller
import com.looker.droidify.installer.model.InstallItem
import com.looker.droidify.installer.model.InstallState
import com.looker.droidify.service.SyncService
import com.looker.droidify.utility.common.Constants
import com.looker.droidify.utility.common.cache.Cache
import com.looker.droidify.utility.common.cache.SessionApkCache
import com.looker.droidify.utility.common.extension.notificationManager
import com.looker.droidify.utility.common.extension.updateAsMutable
import com.looker.droidify.utility.notifications.createInstallNotification
import com.looker.droidify.utility.notifications.installNotification
import com.looker.droidify.utility.notifications.removeInstallNotification
import com.looker.droidify.utility.notifications.updatesAvailableNotification
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class InstallManager(
    private val context: Context,
    private val settingsRepository: SettingsRepository,
) {

    internal val confirmations = InstallConfirmations()
    internal val sessions = SessionInventory(AndroidSessionSource(context)) { error ->
        Log.w("InstallManager", "Could not discard a previous boot session", error)
    }
    internal val conflicts = MutableSharedFlow<SessionConflict>(extraBufferCapacity = 1)
    private val queue = InstallQueue()
    private val updatesMutex = Mutex()
    private val installItems = Channel<InstallItem>()
    private val uninstallItems = Channel<PackageName>()

    val state = MutableStateFlow<Map<PackageName, InstallState>>(emptyMap())

    private val notificationManager by lazy { context.notificationManager }

    suspend operator fun invoke() = coroutineScope {
        launch { checkBoot() }
        installer()
        uninstaller()
    }

    internal suspend fun checkBoot(broadcast: Boolean = false, foreground: Boolean = false) =
        withContext(Dispatchers.IO) {
            try {
                sessions.initialize(bootBroadcast = broadcast, beforeInstall = foreground)
            } catch (e: Exception) {
                Log.w("InstallManager", "Cannot check device boot", e)
            }
        }

    internal suspend fun canUseDownload(name: String, file: String): Boolean =
        settingsRepository.getInitial().installerType != InstallerType.SESSION ||
            sessions.hasDownload(name, file)

    internal suspend fun previousSession(packageName: String, id: Int): SessionConflict? =
        withContext(Dispatchers.IO) {
            try {
                sessions.conflict(packageName)?.takeIf { id in it.ids }
            } catch (e: Exception) {
                Log.w("InstallManager", "Cannot check previous session", e)
                null
            }
        }

    internal suspend fun checkSessions(packageName: String): Boolean {
        val conflict = withContext(Dispatchers.IO) {
            try {
                sessions.conflict(packageName)
            } catch (e: Exception) {
                Log.w("InstallManager", "Cannot check existing sessions", e)
                SessionConflict(packageName, emptySet())
            }
        } ?: return true
        conflicts.tryEmit(conflict)
        return false
    }

    internal suspend fun discardSessions(conflict: SessionConflict): Boolean =
        withContext(Dispatchers.IO) {
            try {
                if (!sessions.discard(conflict)) return@withContext false
                notificationManager?.removeInstallNotification(conflict.packageName)
                true
            } catch (e: Exception) {
                Log.w("InstallManager", "Cannot discard previous sessions", e)
                false
            }
        }

    fun close() {
        uninstallItems.close()
        installItems.close()
    }

    suspend infix fun install(installItem: InstallItem) {
        installItems.send(installItem)
    }

    suspend infix fun uninstall(packageName: PackageName) {
        uninstallItems.send(packageName)
    }

    infix fun remove(packageName: PackageName) {
        updateState { remove(packageName) }
    }

    infix fun setFailed(packageName: PackageName) {
        updateState { put(packageName, InstallState.Failed) }
    }

    internal fun awaitingConfirmation(sessionId: Int) = queue.awaitingConfirmation(sessionId)

    private fun CoroutineScope.installer() = launch {
        queue.consume(
            items = installItems,
            onQueued = { item -> updateState { put(item.packageName, InstallState.Pending) } },
            install = ::processInstall,
        )
    }

    private suspend fun processInstall(item: InstallItem, onSessionCreated: (Int) -> Unit) {
        if (!state.value.containsKey(item.packageName)) return
        val settings = settingsRepository.getInitial()
        if (settings.installerType == InstallerType.SESSION) {
            val name = item.packageName.name
            if (!checkSessions(name)) {
                setFailed(item.packageName)
                return
            }
        }
        // The user can cancel a queued item while the system is listing sessions.
        if (state.value[item.packageName] != InstallState.Pending) return
        if (settings.installerType == InstallerType.SESSION &&
            !sessions.claimDownload(item.packageName.name, item.installFileName)
        ) {
            setFailed(item.packageName)
            return
        }
        updateState { put(item.packageName, InstallState.Installing) }
        notificationManager?.installNotification(
            packageName = item.packageName.name,
            notification = context.createInstallNotification(
                appName = item.packageName.name,
                state = InstallState.Installing,
            ),
        )
        var sessionId: Int? = null
        val installer = currentInstaller(settings) { id ->
            sessionId = id
            sessions.created(id)
            onSessionCreated(id)
        }

        val result = try {
            withContext(Dispatchers.IO) { installer.install(item) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(
                "InstallManager",
                "Install failed for ${item.packageName.name}",
                e,
            )
            InstallState.Failed
        } finally {
            sessionId?.let(sessions::finished)
        }
        if (result == InstallState.Installed && settings.deleteApkOnInstall) {
            try {
                val apkFile = if (settings.installerType == InstallerType.SESSION) {
                    SessionApkCache.current(context).file(item.installFileName)
                } else {
                    Cache.getReleaseFile(context, item.installFileName)
                }
                apkFile.delete()
            } catch (e: java.io.IOException) {
                Log.w("InstallManager", "Cannot access APK after installation", e)
            }
        }
        if (result == InstallState.Installed && SyncService.autoUpdating) {
            refreshAutomaticUpdates()
        }
        notificationManager?.removeInstallNotification(item.packageName.name)
        updateState { put(item.packageName, result) }
    }

    // Two manual confirmations can finish concurrently. Keep the shared notification in order.
    private suspend fun refreshAutomaticUpdates() {
        updatesMutex.withLock<Unit> {
            if (!SyncService.autoUpdating) return
            val updates = Database.ProductAdapter.getUpdates(skipSignatureCheck = false)
            when {
                updates.isEmpty() -> {
                    SyncService.autoUpdating = false
                    notificationManager?.cancel(Constants.NOTIFICATION_ID_UPDATES)
                }
                updates.map { it.packageName } != SyncService.autoUpdateStartedFor -> {
                    notificationManager?.notify(
                        Constants.NOTIFICATION_ID_UPDATES,
                        updatesAvailableNotification(context, updates),
                    )
                }
            }
        }
    }

    private fun CoroutineScope.uninstaller() = launch {
        uninstallItems.consumeEach {
            try {
                val settings = settingsRepository.getInitial()
                withContext(Dispatchers.IO) { currentInstaller(settings).uninstall(it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(
                    "InstallManager",
                    "Uninstall failed for ${it.name}",
                    e,
                )
            }
        }
    }

    private fun currentInstaller(
        settings: Settings,
        onSessionCreated: (Int) -> Unit = {},
    ): Installer = when (settings.installerType) {
        InstallerType.SESSION -> SessionInstaller(context, onSessionCreated)
        InstallerType.SHIZUKU -> ShizukuInstaller(context)
        InstallerType.ROOT -> RootInstaller(context)
    }

    private inline fun updateState(block: MutableMap<PackageName, InstallState>.() -> Unit) {
        state.update { it.updateAsMutable(block) }
    }
}
