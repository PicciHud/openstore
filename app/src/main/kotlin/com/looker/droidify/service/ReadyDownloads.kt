package com.looker.droidify.service

import com.looker.droidify.model.Release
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
    private var lastId = 0L
    private var takenId = 0L

    /**
     * Announces [release] in a single update, so nobody sees the new queue with the previous
     * release. [taken] is true when the caller installs the release itself.
     */
    fun publish(packageName: String, release: Release, taken: Boolean = false) {
        // A new id also makes the same release, chosen again, a new state.
        val success = State.Success(packageName, release, ++lastId)
        if (taken) take(success)
        state.update { it.withItem(success) }
    }

    /** True for the first caller, which installs the release. Older releases are not handed out. */
    fun take(success: State.Success): Boolean {
        if (success.id <= takenId) return false
        takenId = success.id
        return true
    }
}
