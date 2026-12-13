package com.looker.droidify.database

import android.database.Cursor
import android.os.Bundle
import android.os.SystemClock
import androidx.fragment.app.Fragment
import androidx.loader.app.LoaderManager
import androidx.loader.content.Loader
import com.looker.droidify.datastore.model.SortOrder
import com.looker.droidify.model.ProductItem
import java.util.concurrent.ConcurrentHashMap

class CursorOwner : Fragment(), LoaderManager.LoaderCallbacks<Cursor> {

    sealed class Request(val id: Int) {

        data class Available(
            val searchQuery: String,
            val section: ProductItem.Section,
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
    )

    private val activeRequests = ConcurrentHashMap<Int, ActiveRequest>()

    fun attach(callback: Callback, request: Request) {
        val oldActiveRequest = activeRequests[request.id]
        if (oldActiveRequest?.callback != null &&
            oldActiveRequest.callback != callback && oldActiveRequest.cursor != null
        ) {
            oldActiveRequest.callback.onCursorData(oldActiveRequest.request, null)
        }
        val cursor = if (oldActiveRequest?.request == request && oldActiveRequest.cursor != null) {
            val start = SystemClock.elapsedRealtimeNanos()
            callback.onCursorData(request, oldActiveRequest.cursor)
            val nanos = SystemClock.elapsedRealtimeNanos() - start
            SearchMetrics.delivered(request.javaClass.simpleName, true, nanos)
            oldActiveRequest.cursor
        } else {
            null
        }
        activeRequests[request.id] = ActiveRequest(request, callback, cursor)
        if (cursor == null) {
            SearchMetrics.reload(request.javaClass.simpleName, oldActiveRequest?.request != request)
            LoaderManager.getInstance(this).restartLoader(request.id, null, this)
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
        return QueryLoader(requireContext(), onTimed = searchTimer(request)) {
            when (request) {
                is Request.Available ->
                    Database.ProductAdapter
                        .query(
                            installed = false,
                            updates = false,
                            searchQuery = request.searchQuery,
                            section = request.section,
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
                            section = ProductItem.Section.All,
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
                            section = ProductItem.Section.All,
                            order = request.order,
                            signal = it,
                            skipSignatureCheck = request.skipSignatureCheck,
                        )

                is Request.Repositories -> Database.RepositoryAdapter.query(it)
            }
        }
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
        if (activeRequest != null) {
            activeRequests[loader.id] = activeRequest.copy(cursor = data)
            val start = SystemClock.elapsedRealtimeNanos()
            activeRequest.callback?.onCursorData(activeRequest.request, data)
            SearchMetrics.delivered(
                activeRequest.request.javaClass.simpleName,
                false,
                SystemClock.elapsedRealtimeNanos() - start,
            )
        }
    }

    override fun onLoaderReset(loader: Loader<Cursor>) = onLoadFinished(loader, null)
}
