package com.looker.droidify.index

import android.os.Build
import android.os.SystemClock
import android.os.Trace
import android.util.Log
import com.looker.droidify.BuildConfig

/**
 * Timing of one repository update, used to measure sync performance.
 *
 * Debug builds log one line per repository and one per sync queue under the `SyncMetrics` tag.
 * On Android 10 and later every phase is also an async trace section named `Sync:<phase>`,
 * visible in Perfetto. Release builds log nothing, and trace sections cost nothing unless a trace
 * is being recorded. Nothing here changes how the sync behaves.
 */
class SyncMetrics(private val repositoryId: Long) {

    var statusCode: Int = -1
    var bytes: Long = 0

    private val startNanos = SystemClock.elapsedRealtimeNanos()
    private val phases = LinkedHashMap<String, Long>()

    fun add(phase: String, nanos: Long) {
        synchronized(phases) { phases[phase] = (phases[phase] ?: 0L) + nanos }
    }

    @PublishedApi
    internal fun beginSection(phase: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Trace.beginAsyncSection("Sync:$phase", repositoryId.toInt())
        }
    }

    @PublishedApi
    internal fun endSection(phase: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Trace.endAsyncSection("Sync:$phase", repositoryId.toInt())
        }
    }

    fun log(outcome: String) {
        if (!BuildConfig.DEBUG) return
        val totalMs = (SystemClock.elapsedRealtimeNanos() - startNanos) / NANOS_PER_MILLI
        val phaseText = synchronized(phases) {
            phases.entries.joinToString(" ") { (name, nanos) -> "$name=${nanos / NANOS_PER_MILLI}ms" }
        }
        Log.i(
            TAG,
            "repo=$repositoryId status=$statusCode bytes=$bytes $phaseText total=${totalMs}ms outcome=$outcome",
        )
    }

    companion object {
        const val TAG = "SyncMetrics"
        private const val NANOS_PER_MILLI = 1_000_000L

        @Volatile
        private var queueStartNanos = 0L

        @Volatile
        private var queueRepositories = 0

        /** Call when a repository task starts. The first call after [queueFinished] starts a new queue. */
        fun queueTaskStarted() {
            if (queueStartNanos == 0L) queueStartNanos = SystemClock.elapsedRealtimeNanos()
            queueRepositories++
        }

        /** Call when the task queue is empty. Logs the total once per queue. */
        fun queueFinished() {
            val start = queueStartNanos
            if (start == 0L) return
            val count = queueRepositories
            queueStartNanos = 0L
            queueRepositories = 0
            if (!BuildConfig.DEBUG) return
            val totalMs = (SystemClock.elapsedRealtimeNanos() - start) / NANOS_PER_MILLI
            Log.i(TAG, "queue total=${totalMs}ms repositories=$count")
        }
    }
}

/** Runs [block], adding its duration to [phase]. Does nothing extra when the receiver is null. */
inline fun <T> SyncMetrics?.measure(phase: String, block: () -> T): T {
    if (this == null) return block()
    val start = SystemClock.elapsedRealtimeNanos()
    beginSection(phase)
    try {
        return block()
    } finally {
        endSection(phase)
        add(phase, SystemClock.elapsedRealtimeNanos() - start)
    }
}
