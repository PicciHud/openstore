package com.looker.droidify.database

import android.content.Context
import android.database.Cursor
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.os.SystemClock
import androidx.loader.content.AsyncTaskLoader

/**
 * Loads a cursor in the background. [onTimed], when set, receives the row count (null when the
 * load was cancelled) and the time spent querying, filling the first window and preparing rows.
 */
class QueryLoader(
    context: Context,
    private val requestKey: Any? = null,
    private val onTimed: ((rows: Int?, nanos: Long) -> Unit)? = null,
    private val prepare: ((Cursor, CancellationSignal) -> Cursor)? = null,
    private val query: (CancellationSignal) -> Cursor?,
) : AsyncTaskLoader<Cursor>(context) {
    private val observer = ForceLoadContentObserver()
    private var cancellationSignal: CancellationSignal? = null
    private var cursor: Cursor? = null

    /** A new owner can reuse this loader only for the same request and an open cursor. */
    internal fun canReuse(requestKey: Any?): Boolean =
        this.requestKey == requestKey && !isReset && !isAbandoned && cursor?.isClosed == false

    override fun loadInBackground(): Cursor? {
        val cancellationSignal = synchronized(this) {
            if (isLoadInBackgroundCanceled) {
                throw OperationCanceledException()
            }
            val cancellationSignal = CancellationSignal()
            this.cancellationSignal = cancellationSignal
            cancellationSignal
        }
        val startNanos = SystemClock.elapsedRealtimeNanos()
        try {
            val cursor = query(cancellationSignal)
            val result = cursor?.let {
                try {
                    cursor.count // Ensure the cursor window is filled
                    cursor.registerContentObserver(observer)
                    // Observe changes during preparation, before the UI can access the cursor.
                    prepare?.invoke(cursor, cancellationSignal) ?: cursor
                } catch (e: Exception) {
                    cursor.close()
                    throw e
                }
            }
            onTimed?.invoke(cursor?.count ?: 0, SystemClock.elapsedRealtimeNanos() - startNanos)
            return result
        } catch (e: OperationCanceledException) {
            onTimed?.invoke(null, SystemClock.elapsedRealtimeNanos() - startNanos)
            if (isLoadInBackgroundCanceled) return null
            throw e
        } finally {
            synchronized(this) {
                this.cancellationSignal = null
            }
        }
    }

    override fun cancelLoadInBackground() {
        super.cancelLoadInBackground()

        synchronized(this) {
            cancellationSignal?.cancel()
        }
    }

    override fun deliverResult(data: Cursor?) {
        if (isReset) {
            data?.close()
        } else {
            val oldCursor = cursor
            cursor = data
            if (isStarted) {
                super.deliverResult(data)
            }
            if (oldCursor != data) {
                oldCursor.closeIfNeeded()
            }
        }
    }

    override fun onStartLoading() {
        cursor?.let(this::deliverResult)
        if (takeContentChanged() || cursor == null) {
            forceLoad()
        }
    }

    override fun onStopLoading() {
        cancelLoad()
    }

    override fun onCanceled(data: Cursor?) {
        data.closeIfNeeded()
    }

    override fun onReset() {
        super.onReset()

        stopLoading()
        cursor.closeIfNeeded()
        cursor = null
    }

    private fun Cursor?.closeIfNeeded() {
        if (this != null && !isClosed) {
            close()
        }
    }
}
