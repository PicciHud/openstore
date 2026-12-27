package com.looker.droidify.utility.notifications

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.util.Log
import androidx.core.app.NotificationCompat
import com.looker.droidify.R
import com.looker.droidify.installer.model.InstallState
import com.looker.droidify.utility.common.Constants.NOTIFICATION_CHANNEL_INSTALL
import com.looker.droidify.utility.common.Constants.NOTIFICATION_ID_INSTALL
import com.looker.droidify.utility.common.createNotificationChannel
import com.looker.droidify.utility.common.extension.notificationManager

fun NotificationManager.installNotification(
    packageName: String,
    notification: Notification,
) {
    notify(
        installTag(packageName),
        NOTIFICATION_ID_INSTALL,
        notification,
    )
}

fun NotificationManager.removeInstallNotification(
    packageName: String,
) {
    cancel(installTag(packageName), NOTIFICATION_ID_INSTALL)
}

private fun installTag(name: String): String = "install-${name.trim().replace(' ', '_')}"

const val SUCCESS_TIMEOUT = 5_000L

fun Context.createInstallNotification(
    appName: String,
    state: InstallState,
    isUninstall: Boolean = false,
    autoCancel: Boolean = true,
    block: NotificationCompat.Builder.() -> Unit = {},
): Notification {
    return NotificationCompat
        .Builder(this, NOTIFICATION_CHANNEL_INSTALL)
        .apply {
            setAutoCancel(autoCancel)
            setOngoing(false)
            setOnlyAlertOnce(true)
            setColor(Color.GREEN)
            val (title, text) = if (isUninstall) {
                setTimeoutAfter(SUCCESS_TIMEOUT)
                setSmallIcon(R.drawable.ic_delete)
                getString(R.string.uninstalled_application) to
                    getString(R.string.uninstalled_application_DESC, appName)
            } else {
                when (state) {
                    InstallState.Failed -> {
                        setSmallIcon(R.drawable.ic_bug_report)
                        getString(R.string.installation_failed) to
                            getString(R.string.installation_failed_DESC, appName)
                    }

                    InstallState.Pending -> {
                        setSmallIcon(R.drawable.ic_download)
                        getString(R.string.downloaded_FORMAT, appName) to
                            getString(R.string.tap_to_install_DESC)
                    }

                    InstallState.Installing -> {
                        setSmallIcon(R.drawable.ic_download)
                        setProgress(-1, -1, true)
                        getString(R.string.installing) to
                            appName
                    }

                    InstallState.Installed -> {
                        setTimeoutAfter(SUCCESS_TIMEOUT)
                        setSmallIcon(R.drawable.ic_check)
                        getString(R.string.installed) to
                            appName
                    }
                }
            }
            setContentTitle(title)
            setContentText(text)
            block()
        }
        .build()
}

/** Replace the progress or confirmation notification for this package only. */
internal fun Context.notifyInstallSuccess(packageName: String, appName: String) {
    val manager = notificationManager ?: return
    try {
        manager.removeInstallNotification(packageName)
        if (!manager.areNotificationsEnabled()) return
        createNotificationChannel(NOTIFICATION_CHANNEL_INSTALL, getString(R.string.install))
        val launch = packageManager.getLaunchIntentForPackage(packageName)
            ?: packageManager.getLeanbackLaunchIntentForPackage(packageName)
        manager.installNotification(packageName, completedInstallNotification(packageName, appName, launch))
    } catch (e: RuntimeException) {
        // A notification failure must never change the install result or stop the queue.
        Log.w("InstallNotification", "Could not report completed installation", e)
    }
}

internal fun Context.completedInstallNotification(
    packageName: String,
    appName: String,
    launch: Intent?,
): Notification = createInstallNotification(appName, InstallState.Installed) {
    if (launch?.component?.packageName == packageName) {
        setTimeoutAfter(0L)
        setContentTitle(appName)
        setContentText(getString(R.string.installed_tap_to_open))
        setContentIntent(
            PendingIntent.getActivity(
                this@completedInstallNotification,
                0,
                launch,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ),
        )
    }
}
