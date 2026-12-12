package com.looker.droidify.utility.common

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Runs only the last action submitted within [delayMillis], for example one search per pause in
 * typing instead of one per key (R-41). Call it from one thread.
 */
class Debouncer(private val scope: CoroutineScope, private val delayMillis: Long) {

    private var pending: Job? = null

    /** Runs [action] after [delayMillis] unless another action comes first. */
    fun submit(action: () -> Unit) {
        pending?.cancel()
        pending = scope.launch {
            delay(delayMillis)
            action()
        }
    }

    /** Drops the pending action and runs [action] at once. */
    fun now(action: () -> Unit) {
        pending?.cancel()
        pending = null
        action()
    }
}
