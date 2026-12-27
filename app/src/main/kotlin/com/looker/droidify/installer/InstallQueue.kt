package com.looker.droidify.installer

import com.looker.droidify.installer.model.InstallItem
import com.looker.droidify.utility.common.extension.addAndCompute
import com.looker.droidify.utility.common.extension.filter
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** Serialize installs until Android asks the user to decide or the installer finishes. */
internal class InstallQueue {
    private val preparing = ConcurrentHashMap<Int, CompletableDeferred<Unit>>()

    fun awaitingConfirmation(sessionId: Int) {
        preparing.remove(sessionId)?.complete(Unit)
    }

    suspend fun consume(
        items: ReceiveChannel<InstallItem>,
        onQueued: (InstallItem) -> Unit,
        install: suspend (InstallItem, (Int) -> Unit) -> Unit,
    ) = coroutineScope {
        // The channel producer and the finishing installs can run on different IO threads.
        val reserved = ConcurrentHashMap.newKeySet<String>()
        items.filter { item ->
            reserved.addAndCompute(item.packageName.name) { added ->
                if (added) onQueued(item)
            }
        }.consumeEach { item ->
            val next = CompletableDeferred<Unit>()
            launch {
                var sessionId: Int? = null
                try {
                    install(item) { id ->
                        sessionId = id
                        preparing[id] = next
                    }
                } finally {
                    // A suspended confirmation frees the queue, but only completion frees the app.
                    sessionId?.let { preparing.remove(it, next) }
                    reserved.remove(item.packageName.name)
                    next.complete(Unit)
                }
            }
            next.await()
        }
    }
}
