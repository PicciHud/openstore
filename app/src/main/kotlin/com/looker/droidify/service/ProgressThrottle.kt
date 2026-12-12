package com.looker.droidify.service

/**
 * Lets a progress update through at most once every [intervalMillis] and always when the stage
 * changes (R-06). Sync progress arrives once per 8 KiB read, and each update launched a
 * coroutine. Calls come from one sync at a time, so no locking is needed.
 */
internal class ProgressThrottle<S : Any>(private val intervalMillis: Long) {
    private var lastStage: S? = null
    private var lastTime = 0L

    fun shouldEmit(stage: S, nowMillis: Long): Boolean {
        if (stage == lastStage && nowMillis - lastTime < intervalMillis) return false
        lastStage = stage
        lastTime = nowMillis
        return true
    }
}
