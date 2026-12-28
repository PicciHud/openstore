package com.looker.droidify.database

import android.database.Cursor
import android.os.Bundle
import android.os.SystemClock
import androidx.fragment.app.Fragment
import androidx.loader.app.LoaderManager
import androidx.loader.content.Loader
import com.looker.droidify.datastore.model.SortOrder
import com.looker.droidify.model.ProductFilter
import com.looker.droidify.ui.appList.UpdatesCursor
import java.util.concurrent.ConcurrentHashMap

class CursorOwner : Fragment(), LoaderManager.LoaderCallbacks<Cursor> {

    sealed class Request(val id: Int) {

        data class Available(
            val searchQuery: String,
            val filter: ProductFilter,
            val order: SortOrder,
            val skipSignatureCheck: Boolean = false,
        ) : Request(1)

        data class Installed(
            val searchQuery: String,
            val order: SortOrder,
            val skipSignatureCheck: Boolean = false,
        ) : Request(2)

        data class Updates(
            val searchQuery: String,
            val order: SortOrder,
            val skipSignatureCheck: Boolean = false,
            val checkSilent: Boolean = false,
            val exclusionRevision: Long = 0L,
        ) : Request(3)

        data object Repositories : Request(4)
    }

    interface Callback {
        fun onCursorData(request: Request, cursor: Cursor?)
    }

    private data class ActiveRequest(
        val request: Request,
        val callback: Callback?,
        val cursor: Cursor?,
        val loader: Loader<Cursor>? = null,
        val loading: Boolean = false,
        val reused: Boolean = false,
    )

    private val activeRequests = ConcurrentHashMap<Int, ActiveRequest>()

    fun attach(callback: Callback, request: Request) {
        val oldActiveRequest = activeRequests[request.id]
        val oldCursor = oldActiveRequest?.cursor?.takeUnless { it.isClosed }
        // A view can attach directly and then again from its initial flow emission.
        // Do not deliver the same open cursor twice or restart an in-flight load.
        if (oldActiveRequest != null && oldActiveRequest.request == request &&
            oldActiveRequest.callback == callback && oldCursor != null
        ) {
            return
        }
        if (oldActiveRequest != null && oldActiveRequest.request == request &&
            oldActiveRequest.loading && oldActiveRequest.cursor == null
        ) {
            activeRequests[request.id] = oldActiveRequest.copy(callback = callback)
            return
        }
        if (oldActiveRequest?.callback != null &&
            oldActiveRequest.callback != callback && oldActiveRequest.cursor != null
        ) {
            oldActiveRequest.callback.onCursorData(oldActiveRequest.request, null)
        }
        val cursor = if (oldActiveRequest != null && oldActiveRequest.request == request &&
            oldCursor != null
        ) {
            val start = SystemClock.elapsedRealtimeNanos()
            callback.onCursorData(request, oldCursor)
            val nanos = SystemClock.elapsedRealtimeNanos() - start
            SearchMetrics.delivered(request.javaClass.simpleName, true, nanos)
            oldCursor
        } else {
            null
        }
        val stillLoading = oldActiveRequest != null &&
            oldActiveRequest.request == request && oldActiveRequest.loading
        val retainedLoader = if (cursor != null && oldActiveRequest != null &&
            oldActiveRequest.request == request
        ) {
            oldActiveRequest.loader
        } else {
            null
        }
        activeRequests[request.id] = ActiveRequest(
            request = request,
            callback = callback,
            cursor = cursor,
            loader = retainedLoader,
            loading = cursor == null || stillLoading,
        )
        if (cursor == null) {
            val loaderManager = LoaderManager.getInstance(this)
            // A recreated owner has no local state; LoaderManager can still retain a completed load.
            val reusableLoader = if (oldActiveRequest == null) {
                loaderManager.getLoader<Cursor>(request.id) as? QueryLoader
            } else {
                null
            }
            if (reusableLoader != null && reusableLoader.canReuse(request)) {
                // initLoader can redeliver synchronously, so install its identity first.
                activeRequests[request.id] = ActiveRequest(
                    request = request,
                    callback = callback,
                    cursor = null,
                    loader = reusableLoader,
                    loading = true,
                    reused = true,
                )
                loaderManager.initLoader(request.id, null, this)
                return
            }
            SearchMetrics.reload(request.javaClass.simpleName, oldActiveRequest?.request != request)
            val loader = loaderManager.restartLoader(request.id, null, this)
            val currentRequest = activeRequests[request.id]
            if (currentRequest != null && currentRequest.request == request &&
                currentRequest.loading && currentRequest.loader == null
            ) {
                activeRequests[request.id] = currentRequest.copy(loader = loader)
            }
        }
    }

    fun detach(callback: Callback) {
        for (id in activeRequests.keys) {
            val activeRequest = activeRequests[id]!!
            if (activeRequest.callback == callback) {
                activeRequests[id] = activeRequest.copy(callback = null)
            }
        }
    }

    override fun onCreateLoader(id: Int, args: Bundle?): Loader<Cursor> {
        val request = activeRequests[id]!!.request
        val context = requireContext().applicationContext
        val loader = QueryLoader(
            context,
            requestKey = request,
            onTimed = searchTimer(request),
            prepare = if (request is Request.Updates) {
                { cursor, signal -> UpdatesCursor(cursor, context, request.checkSilent, signal) }
            } else null,
        ) {
            when (request) {
                is Request.Available ->
                    Database.ProductAdapter
                        .query(
                            installed = false,
                            updates = false,
                            searchQuery = request.searchQuery,
                            filter = request.filter,
                            order = request.order,
                            signal = it,
                            skipSignatureCheck = request.skipSignatureCheck,
                        )

                is Request.Installed ->
                    Database.ProductAdapter
                        .query(
                            installed = true,
                            updates = false,
                            searchQuery = request.searchQuery,
                            order = request.order,
                            signal = it,
                            skipSignatureCheck = request.skipSignatureCheck,
                        )

                is Request.Updates ->
                    Database.ProductAdapter
                        .query(
                            installed = true,
                            updates = true,
                            searchQuery = request.searchQuery,
                            order = request.order,
                            signal = it,
                            skipSignatureCheck = request.skipSignatureCheck,
                        )

                is Request.Repositories -> Database.RepositoryAdapter.query(it)
            }
        }
        val currentRequest = activeRequests[id]
        if (currentRequest != null) {
            activeRequests[id] = currentRequest.copy(loader = loader, loading = true, reused = false)
        }
        return loader
    }

    private fun searchTimer(request: Request): ((Int?, Long) -> Unit)? {
        val (list, searchQuery) = when (request) {
            is Request.Available -> "available" to request.searchQuery
            is Request.Installed -> "installed" to request.searchQuery
            is Request.Updates -> "updates" to request.searchQuery
            Request.Repositories -> return null
        }
        return { rows, nanos ->
            if (rows == null) {
                SearchMetrics.cancelled(list, searchQuery.length, nanos)
            } else {
                SearchMetrics.log(list, searchQuery.length, rows, nanos)
            }
        }
    }

    override fun onLoadFinished(loader: Loader<Cursor>, data: Cursor?) {
        val activeRequest = activeRequests[loader.id]
        if (activeRequest != null && activeRequest.loader === loader) {
            activeRequests[loader.id] = activeRequest.copy(
                cursor = data,
                loading = false,
                reused = false,
            )
            val start = SystemClock.elapsedRealtimeNanos()
            activeRequest.callback?.onCursorData(activeRequest.request, data)
            SearchMetrics.delivered(
                activeRequest.request.javaClass.simpleName,
                activeRequest.reused,
                SystemClock.elapsedRealtimeNanos() - start,
            )
        }
    }

    override fun onLoaderReset(loader: Loader<Cursor>) = onLoadFinished(loader, null)
}
