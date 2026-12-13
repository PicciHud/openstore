package com.looker.droidify.ui.appList

import com.looker.droidify.model.Product
import com.looker.droidify.network.DataSize

/** What a row of the Updates list shows besides the name: new version, size and changes. */
data class UpdateInfo(
    val newVersion: String,
    val size: Long,
    val whatsNew: String,
) {
    /** "installed → new · size", or "new · size" when the installed version is unknown. */
    fun versionLine(installedVersion: String): String {
        val versions = versions(installedVersion)
        return if (size > 0) "$versions · ${DataSize(size)}" else versions
    }

    /** "installed → new · read / total" while the update downloads. */
    fun downloadLine(installedVersion: String, read: Long, total: Long): String =
        "${versions(installedVersion)} · ${DataSize(read)} / ${DataSize(total)}"

    private fun versions(installedVersion: String): String =
        if (installedVersion.isBlank() || installedVersion == newVersion) {
            newVersion
        } else {
            "$installedVersion → $newVersion"
        }
}

fun Product.toUpdateInfo() = UpdateInfo(
    newVersion = version,
    size = displayRelease?.size ?: 0L,
    whatsNew = whatsNew.trim(),
)
