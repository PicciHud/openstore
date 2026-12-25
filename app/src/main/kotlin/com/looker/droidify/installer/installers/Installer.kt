package com.looker.droidify.installer.installers

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import com.looker.droidify.data.model.PackageName
import com.looker.droidify.installer.model.InstallItem
import com.looker.droidify.installer.model.InstallState
import com.looker.droidify.utility.common.extension.intent

interface Installer {

    suspend fun install(installItem: InstallItem): InstallState

    suspend fun uninstall(packageName: PackageName)
}

@Suppress("DEPRECATION")
fun Context.uninstallPackage(packageName: PackageName) {
    try {
        startActivity(
            intent(Intent.ACTION_UNINSTALL_PACKAGE) {
                data = "package:${packageName.name}".toUri()
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            },
        )
    } catch (e: Exception) {
        e.printStackTrace()
    }
}
