package com.looker.droidify.service

import com.looker.droidify.model.Release
import com.looker.droidify.service.DownloadService.DownloadState
import com.looker.droidify.service.DownloadService.State
import com.looker.droidify.utility.common.extension.updateAsMutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Announces in [state] the downloaded releases that are ready to install. */
internal class ReadyDownloads(private val state: MutableStateFlow<DownloadState>) {

    fun publish(packageName: String, release: Release) {
        state.update { it.copy(queue = it.queue.updateAsMutable { add("") }) }
        state.update { it.withItem(State.Success(packageName, release)) }
    }
}
