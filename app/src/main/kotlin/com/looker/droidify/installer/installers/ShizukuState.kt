package com.looker.droidify.installer.installers

import android.content.Context
import com.looker.droidify.datastore.model.InstallerType

data class ShizukuState(
    val isNotInstalled: Boolean,
    val isNotGranted: Boolean,
    val isNotAlive: Boolean,
) {
    val check: Boolean
        get() = isNotInstalled || isNotAlive || isNotGranted
}

/**
 * Null when Shizuku is not the selected installer, or Sui is available: nothing to check.
 * When Shizuku is alive but the permission is missing, asks for it and waits for the answer,
 * so it must run on a screen, never in a background job.
 */
suspend fun checkShizuku(context: Context, installerType: InstallerType): ShizukuState? {
    if (installerType != InstallerType.SHIZUKU) return null
    val isAlive = isShizukuAlive()
    if (isSuiAvailable()) return null

    val isGranted = if (isAlive) {
        if (isShizukuGranted()) {
            true
        } else {
            requestPermissionListener()
        }
    } else {
        false
    }
    return ShizukuState(
        isNotInstalled = !isShizukuInstalled(context),
        isNotGranted = !isGranted,
        isNotAlive = !isAlive,
    )
}

/**
 * Automatic updates run without a screen: they cannot ask for the permission, so they stop
 * when Shizuku is the selected installer but it is not running or the permission is missing.
 * Pure decision, kept separate from the Shizuku calls so it can be unit tested.
 */
fun shizukuBlocksAutoUpdate(
    installerType: InstallerType,
    isAlive: Boolean,
    isGranted: Boolean,
    suiAvailable: Boolean,
): Boolean = installerType == InstallerType.SHIZUKU && !suiAvailable && (!isAlive || !isGranted)
