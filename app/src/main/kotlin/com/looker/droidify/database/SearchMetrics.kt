package com.looker.droidify.database

import android.util.Log
import com.looker.droidify.BuildConfig

/**
 * Timing of app list queries with a search text, used to measure search performance.
 *
 * Debug builds log one line per query under the `SearchMetrics` tag; release builds log nothing.
 * The search text itself is never logged, only its length.
 */
object SearchMetrics {
    const val TAG = "SearchMetrics"
    private const val NANOS_PER_MILLI = 1_000_000L

    fun log(list: String, queryLength: Int, rows: Int, nanos: Long) {
        if (!BuildConfig.DEBUG) return
        Log.i(TAG, "list=$list queryLength=$queryLength rows=$rows time=${nanos / NANOS_PER_MILLI}ms")
    }

    fun cancelled(list: String, queryLength: Int, nanos: Long) {
        if (!BuildConfig.DEBUG) return
        Log.i(TAG, "list=$list queryLength=$queryLength cancelled time=${nanos / NANOS_PER_MILLI}ms")
    }
}
