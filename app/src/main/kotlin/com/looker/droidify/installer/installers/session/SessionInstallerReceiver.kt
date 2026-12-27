package com.looker.droidify.installer.installers.session

import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.util.Log
import androidx.core.net.toUri
import com.looker.droidify.MainActivity
import com.looker.droidify.R
import com.looker.droidify.data.model.toPackageName
import com.looker.droidify.installer.InstallManager
import com.looker.droidify.installer.model.InstallState
import com.looker.droidify.utility.common.Constants.NOTIFICATION_CHANNEL_INSTALL
import com.looker.droidify.utility.common.createNotificationChannel
import com.looker.droidify.utility.common.extension.getPackageName
import com.looker.droidify.utility.common.extension.notificationManager
import com.looker.droidify.utility.getParcelableExtraCompat
import com.looker.droidify.utility.notifications.createInstallNotification
import com.looker.droidify.utility.notifications.installNotification
import com.looker.droidify.utility.notifications.removeInstallNotification
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class SessionInstallerReceiver : BroadcastReceiver() {

    // This is a cyclic dependency injection, I know but this is the best option for now
    @Inject
    lateinit var installManager: InstallManager

    override fun onReceive(context: Context, intent: Intent) {
        if (!intent.hasExtra(PackageInstaller.EXTRA_STATUS)) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)
        val sessionId = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        val uninstall = intent.getBooleanExtra(ACTION_UNINSTALL, false)
        // A late cancellation must not clear a newer notification for the same package.
        if (!uninstall && installManager.sessions.isRetired(sessionId)) return
        if (status != PackageInstaller.STATUS_PENDING_USER_ACTION) {
            if (!uninstall) {
                installManager.sessions.finished(sessionId)
                installManager.confirmations.finish(sessionId)
            }
            notifyStatus(intent, context)
            return
        }

        val prompt = intent.getParcelableExtraCompat<Intent>(Intent.EXTRA_INTENT)
        if (!uninstall) {
            if (sessionId < 0) return
            installManager.sessions.created(sessionId)
            installManager.awaitingConfirmation(sessionId)
            val packageName = intent.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME) ?: return
            val request = installManager.confirmations.register(sessionId, packageName, prompt ?: return)
                ?: return
            val appName = intent.getStringExtra(EXTRA_APP_NAME) ?: packageName
            context.notificationManager?.installNotification(
                packageName,
                confirmationNotification(context, request, appName),
            )
            return
        }

        if (prompt != null) {
            try {
                context.startActivity(prompt.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: ActivityNotFoundException) {
                Log.w("SessionInstaller", "No activity for the confirmation", e)
            } catch (e: SecurityException) {
                Log.w("SessionInstaller", "Cannot open the confirmation", e)
            }
        }
    }

    private fun notifyStatus(intent: Intent, context: Context) {
        val packageManager = context.packageManager
        val notificationManager = context.notificationManager

        context.createNotificationChannel(
            id = NOTIFICATION_CHANNEL_INSTALL,
            name = context.getString(R.string.install),
        )

        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)
        val packageName = intent.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        val isUninstall = intent.getBooleanExtra(ACTION_UNINSTALL, false)

        if (packageName != null) {
            // Prefer the app name sent with the install intent over the package-derived one.
            val appName = intent.getStringExtra(EXTRA_APP_NAME)
                ?: packageManager.getPackageName(packageName)?.toString()
                ?: packageName.substringAfterLast('.')
            when (status) {
                PackageInstaller.STATUS_SUCCESS -> {
                    notificationManager?.removeInstallNotification(packageName)
                    val notification = context.createInstallNotification(
                        appName = appName,
                        state = InstallState.Installed,
                        isUninstall = isUninstall,
                    ) {
                        setTimeoutAfter(SUCCESS_TIMEOUT)
                    }
                    notificationManager?.installNotification(
                        packageName = packageName,
                        notification = notification,
                    )
                }

                PackageInstaller.STATUS_FAILURE_ABORTED -> {
                    notificationManager?.removeInstallNotification(packageName)
                    installManager.setFailed(packageName.toPackageName())
                }

                else -> {
                    installManager.remove(packageName.toPackageName())
                    val notification = context.createInstallNotification(
                        appName = appName,
                        state = InstallState.Failed,
                        isUninstall = isUninstall,
                    ) {
                        setContentText(message)
                    }
                    notificationManager?.installNotification(
                        packageName = packageName,
                        notification = notification,
                    )
                }
            }
        }
    }

    companion object {
        const val ACTION_UNINSTALL = "action_uninstall"
        const val EXTRA_APP_NAME = "app_name"

        private const val SUCCESS_TIMEOUT = 5_000L
    }
}

/** Only the details activity is launched by the notification. */
internal fun confirmationNotification(
    context: Context,
    request: InstallConfirmations.Request,
    appName: String,
) = context.createInstallNotification(appName, InstallState.Pending, autoCancel = false) {
    setOngoing(true)
    val details = Intent(context, MainActivity::class.java)
        .setAction(MainActivity.ACTION_INSTALL_DETAILS)
        .setData("package:${request.packageName}".toUri())
        .putExtra(PackageInstaller.EXTRA_SESSION_ID, request.id)
        .putExtra(InstallConfirmations.EXTRA_TOKEN, request.token)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    setContentIntent(
        PendingIntent.getActivity(
            context,
            request.id,
            details,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        ),
    )
}
