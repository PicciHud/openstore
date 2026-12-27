package com.looker.droidify.service

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** All operations run on the service's main dispatcher, including completion after IO cleanup. */
internal class DownloadQueue<T : Any>(
    private val scope: CoroutineScope,
    private val packageName: (T) -> String,
    private val onIdle: () -> Unit,
    private val download: suspend (T) -> Unit,
) {
    private val waiting = linkedMapOf<String, T>()
    private var owner: Job? = null
    var current: T? = null
        private set

    fun enqueue(task: T) {
        val key = packageName(task)
        waiting.remove(key)
        waiting[key] = task
        if (current?.let(packageName) == key) owner?.cancel()
        if (owner == null) startNext()
    }

    fun cancel(key: String): Boolean {
        val removed = waiting.remove(key) != null
        if (current?.let(packageName) != key || owner?.isActive != true) return removed
        owner?.cancel()
        return true
    }

    fun cancelAll() {
        waiting.clear()
        owner?.cancel()
    }

    private fun startNext() {
        val task = waiting.values.firstOrNull() ?: return onIdle()
        waiting.remove(packageName(task))
        val job = scope.launch(start = CoroutineStart.LAZY) { download(task) }
        current = task
        owner = job
        // A cancelled job still owns its partial file until completion. This also handles
        // cancellation before the coroutine body (and its finally block) ever runs.
        job.invokeOnCompletion {
            scope.launch {
                if (owner !== job) return@launch
                current = null
                owner = null
                startNext()
            }
        }
        job.start()
    }
}
