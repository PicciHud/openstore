package com.looker.droidify.installer.installers.session

import android.content.pm.PackageManager
import android.os.Build

/**
 * Lowest target SDK that an update needs to install without user action on each Android version,
 * as listed in PackageInstaller.SessionParams#setRequireUserAction. Null for Android versions
 * before 12 (always asks) and for versions newer than the list (the rule changes every year).
 */
internal fun silentUpdateMinTarget(sdk: Int): Int? = when (sdk) {
    Build.VERSION_CODES.S, Build.VERSION_CODES.S_V2 -> 29
    Build.VERSION_CODES.TIRAMISU -> 30
    Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> 31
    Build.VERSION_CODES.VANILLA_ICE_CREAM -> 33
    36 -> 34
    37 -> 35
    else -> null
}

/**
 * Whether the session installer can apply an update without asking: Android 12 or later, an update
 * that targets a recent enough SDK, and OpenStore as owner of the installed app (its update owner,
 * or its installer of record when it has none). OpenStore declares
 * UPDATE_PACKAGES_WITHOUT_USER_ACTION and asks for USER_ACTION_NOT_REQUIRED (SessionInstaller).
 */
fun canUpdateWithoutUserAction(sdk: Int, updateTargetSdk: Int, owner: String?, self: String): Boolean {
    val minTarget = silentUpdateMinTarget(sdk) ?: return false
    return updateTargetSdk >= minTarget && owner == self
}

/** The app that owns the updates of [packageName], or null when unknown (before Android 11). */
fun PackageManager.updateOwner(packageName: String): String? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
    val info = try {
        getInstallSourceInfo(packageName)
    } catch (_: PackageManager.NameNotFoundException) {
        return null
    }
    val updateOwner = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        info.updateOwnerPackageName
    } else {
        null
    }
    return updateOwner ?: info.installingPackageName
}
