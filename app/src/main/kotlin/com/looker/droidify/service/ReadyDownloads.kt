package com.looker.droidify.service

import com.looker.droidify.installer.model.InstallItem
import com.looker.droidify.service.DownloadService.DownloadState
import com.looker.droidify.service.DownloadService.State
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * Announces in [state] the downloaded releases that are ready to install, and hands each one to the
 * installer once: the state keeps the last release, so a page that is built again still reads it.
 * Used on the main thread only.
 */
internal class ReadyDownloads(private val state: MutableStateFlow<DownloadState>) {
    private var available: State.Success? = null

    fun publish(item: InstallItem, taken: Boolean = false) {
        val success = State.Success(item)
        available = success.takeUnless { taken }
        state.update { it.withItem(success) }
    }

    fun take(pagePackageName: String, success: State.Success): Boolean {
        if (success.packageName != pagePackageName || success !== available) return false
        available = null
        return true
    }
}
