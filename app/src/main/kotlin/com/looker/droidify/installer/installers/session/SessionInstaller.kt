package com.looker.droidify.installer.installers.session

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageInstaller.SessionParams.MODE_FULL_INSTALL
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.looker.droidify.data.model.PackageName
import com.looker.droidify.installer.installers.Installer
import com.looker.droidify.installer.model.InstallItem
import com.looker.droidify.installer.model.InstallState
import com.looker.droidify.utility.common.SdkCheck
import com.looker.droidify.utility.common.cache.SessionApkCache
import com.looker.droidify.utility.common.sdkAbove
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

class SessionInstaller(
    private val context: Context,
    private val onSessionCreated: (Int) -> Unit,
) : Installer {

    private val installer = context.packageManager.packageInstaller
    private fun statusIntent() = Intent(context, SessionInstallerReceiver::class.java)

    companion object {
        private val flags = if (SdkCheck.isSnowCake) PendingIntent.FLAG_MUTABLE else 0
    }

    override suspend fun install(
        installItem: InstallItem,
    ): InstallState {
        val cacheFile = SessionApkCache.current(context).file(installItem.installFileName)
        if (!cacheFile.isFile) return InstallState.Failed
        val jobContext = currentCoroutineContext()
        jobContext.ensureActive()
        val completion = CompletableDeferred<InstallState>()
        val id = installer.createSession(sessionParams(installItem))

        val callback = object : PackageInstaller.SessionCallback() {
            override fun onCreated(sessionId: Int) {}
            override fun onBadgingChanged(sessionId: Int) {}
            override fun onActiveChanged(sessionId: Int, active: Boolean) {}
            override fun onProgressChanged(sessionId: Int, progress: Float) {}
            override fun onFinished(sessionId: Int, success: Boolean) {
                if (sessionId == id) {
                    completion.complete(if (success) InstallState.Installed else InstallState.Failed)
                }
            }
        }

        try {
            onSessionCreated(id)
            installer.registerSessionCallback(callback, Handler(Looper.getMainLooper()))
            installer.openSession(id).use { session ->
                cacheFile.inputStream().use { input ->
                    session.openWrite(cacheFile.name, 0, cacheFile.length()).use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            jobContext.ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                        }
                        session.fsync(output)
                    }
                }

                // Include the package even when the pending-action callback omits it.
                val intent = statusIntent()
                    .putExtra(SessionInstallerReceiver.EXTRA_APP_NAME, installItem.appName)
                    .putExtra(PackageInstaller.EXTRA_PACKAGE_NAME, installItem.packageName.name)
                    .putExtra(PackageInstaller.EXTRA_SESSION_ID, id)
                val result = PendingIntent.getBroadcast(context, id, intent, flags)
                jobContext.ensureActive()
                session.commit(result.intentSender)
            }
            return completion.await()
        } finally {
            try {
                installer.unregisterSessionCallback(callback)
            } finally {
                if (!completion.isCompleted) abandonInterrupted(id)
            }
        }
    }

    private fun abandonInterrupted(id: Int) {
        try {
            installer.abandonSession(id)
        } catch (e: SecurityException) {
            Log.w("SessionInstaller", "Cannot abandon interrupted session", e)
        }
    }

    @SuppressLint("MissingPermission")
    override suspend fun uninstall(packageName: PackageName) {
        val intent = statusIntent().putExtra(SessionInstallerReceiver.ACTION_UNINSTALL, true)
        val pendingIntent = PendingIntent.getBroadcast(context, -1, intent, flags)
        installer.uninstall(packageName.name, pendingIntent.intentSender)
    }

    private fun sessionParams(installItem: InstallItem) =
        PackageInstaller.SessionParams(MODE_FULL_INSTALL).apply {
            setAppPackageName(installItem.packageName.name)
            sdkAbove(sdk = Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
            sdkAbove(sdk = Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                setRequestUpdateOwnership(true)
            }
            sdkAbove(sdk = Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                val unarchiveId = installItem.unarchiveId
                if (unarchiveId != null) {
                    setUnarchiveId(unarchiveId)
                }
            }
        }
}
