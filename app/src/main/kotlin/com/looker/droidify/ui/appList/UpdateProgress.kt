package com.looker.droidify.ui.appList

import com.looker.droidify.data.model.PackageName
import com.looker.droidify.installer.model.InstallState
import com.looker.droidify.service.DownloadService

/** Where an app of the Updates list is in its update: queued, downloading or installing. */
sealed interface UpdateProgress {
    data object Queued : UpdateProgress

    data class Downloading(val read: Long, val total: Long?) : UpdateProgress {
        /** 0-100, or null while the size is unknown. */
        val percent: Int?
            get() = total?.takeIf { it > 0 }?.let { (read * 100 / it).toInt().coerceIn(0, 100) }
    }

    data object Installing : UpdateProgress
}

/** The progress of every app that is being updated, by package name. Installs come last. */
fun updateProgress(
    download: DownloadService.DownloadState,
    installs: Map<PackageName, InstallState>,
): Map<String, UpdateProgress> = buildMap {
    // The download queue may hold an empty placeholder after a finished download.
    download.queue.filter { it.isNotEmpty() }.forEach { put(it, UpdateProgress.Queued) }
    when (val current = download.currentItem) {
        is DownloadService.State.Connecting ->
            put(current.packageName, UpdateProgress.Downloading(0, null))

        is DownloadService.State.Downloading -> put(
            current.packageName,
            UpdateProgress.Downloading(current.read.value, current.total?.value),
        )

        else -> Unit
    }
    for ((packageName, state) in installs) {
        if (state == InstallState.Pending || state == InstallState.Installing) {
            put(packageName.name, UpdateProgress.Installing)
        }
    }
}

/** The card above the Updates list: how many apps are being updated and the current download. */
data class UpdatesActivity(val count: Int, val current: UpdateProgress.Downloading?) {
    companion object {
        fun of(progress: Map<String, UpdateProgress>): UpdatesActivity? =
            if (progress.isEmpty()) {
                null
            } else {
                UpdatesActivity(
                    count = progress.size,
                    current = progress.values.filterIsInstance<UpdateProgress.Downloading>()
                        .firstOrNull(),
                )
            }
    }
}
