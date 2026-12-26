package com.looker.droidify.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.looker.droidify.database.Database
import com.looker.droidify.datastore.SettingsRepository
import com.looker.droidify.utility.common.Constants
import com.looker.droidify.utility.common.extension.getPackageInfoCompat
import com.looker.droidify.utility.common.extension.notificationManager
import com.looker.droidify.utility.extension.toInstalledItem
import com.looker.droidify.utility.notifications.updatesAvailableNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class InstalledAppReceiver(
    private val packageManager: PackageManager,
    private val settingsRepository: SettingsRepository,
) : BroadcastReceiver() {

    // Package changes are handled off the main thread, one at a time.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        val packageName =
            intent.data?.let { if (it.scheme == "package") it.schemeSpecificPart else null }
                ?: return
        val pendingResult = goAsync()
        scope.launch {
            try {
                handle(context, intent, packageName)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun handle(context: Context, intent: Intent, packageName: String) {
        when (intent.action.orEmpty()) {
            Intent.ACTION_PACKAGE_ADDED -> {
                val packageInfo = packageManager.getPackageInfoCompat(packageName) ?: return
                Database.InstalledAdapter.put(packageInfo.toInstalledItem())
            }

            Intent.ACTION_PACKAGE_REMOVED -> {
                // An update sends REMOVED with EXTRA_REPLACING and then ADDED: only a real
                // uninstall changes the installed table here.
                if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return
                Database.InstalledAdapter.delete(packageName)
            }

            else -> return
        }
        refreshUpdatesNotification(context)
    }

    /** Re-posts or clears the updates notification after an install or uninstall. */
    private suspend fun refreshUpdatesNotification(context: Context) {
        val nm = context.notificationManager ?: return
        if (nm.activeNotifications.none { it.id == Constants.NOTIFICATION_ID_UPDATES }) return
        val settings = settingsRepository.getInitial()
        val updates = Database.ProductAdapter.getUpdates(skipSignatureCheck = false)
        if (!settings.notifyUpdate || updates.isEmpty()) {
            nm.cancel(Constants.NOTIFICATION_ID_UPDATES)
        } else {
            nm.notify(
                Constants.NOTIFICATION_ID_UPDATES,
                updatesAvailableNotification(context, updates),
            )
        }
    }
}
