package com.looker.droidify.ui.appList

import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.CursorWrapper
import android.os.Build
import android.os.CancellationSignal
import com.looker.droidify.content.ProductPreferences
import com.looker.droidify.database.Database
import com.looker.droidify.installer.installers.session.canUpdateWithoutUserAction
import com.looker.droidify.installer.installers.session.updateOwner
import com.looker.droidify.utility.common.extension.getPackageInfoCompat
import java.util.Locale

/** Prepared by QueryLoader before the cursor is handed to the adapter. */
internal class UpdatesCursor(
    cursor: Cursor,
    context: Context,
    checkSilent: Boolean,
    signal: CancellationSignal,
) : CursorWrapper(cursor) {
    val infos = cursor.readUpdateInfos(context, checkSilent, signal)
    val summary = infos.size to infos.values.sumOf { it.size }
}

/** New version, size, changes and new permissions of every row of the Updates list. */
private fun Cursor.readUpdateInfos(
    context: Context,
    checkSilent: Boolean,
    signal: CancellationSignal,
): Map<String, UpdateInfo> {
    val cursor = this
    val packageManager = context.packageManager
    val self = context.packageName
    return buildMap {
        for (position in 0 until cursor.count) {
            signal.throwIfCanceled()
            cursor.moveToPosition(position)
            val product = Database.ProductAdapter.transformUpdateProduct(cursor) ?: continue
            val packageName = Database.ProductAdapter.transformPackageName(cursor)
            val info = product.toUpdateInfo()
            val manual = ProductPreferences[packageName].excludeFromAutoUpdate
            val needsConfirmation = checkSilent && !manual && !canUpdateWithoutUserAction(
                sdk = Build.VERSION.SDK_INT,
                updateTargetSdk = product.displayRelease?.targetSdkVersion ?: 0,
                owner = packageManager.updateOwner(packageName),
                self = self,
            )
            put(
                packageName,
                info.copy(
                    newPermissions = packageManager.newPermissionLabels(
                        packageName,
                        product.displayRelease?.permissions.orEmpty(),
                    ),
                    manual = manual,
                    needsConfirmation = needsConfirmation,
                ),
            )
        }
    }
}

/**
 * Labels of the permissions that the release asks for and the installed version does not.
 * Permissions that this device does not define (of other apps) have no label and are left out,
 * as in the permissions of the app page.
 */
private fun PackageManager.newPermissionLabels(
    packageName: String,
    release: List<String>,
): List<String> {
    if (release.isEmpty()) return emptyList()
    val info = getPackageInfoCompat(packageName, PackageManager.GET_PERMISSIONS)
        ?: return emptyList()
    // An installed version without permissions has none to compare: all are new.
    val installed = info.requestedPermissions.orEmpty().toSet()
    return newPermissions(release, installed).mapNotNull { permission ->
        try {
            getPermissionInfo(permission, 0).loadLabel(this).toString()
                .replaceFirstChar { it.titlecase(Locale.getDefault()) }
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }
}
