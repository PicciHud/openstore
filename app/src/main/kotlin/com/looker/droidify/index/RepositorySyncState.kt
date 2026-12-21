package com.looker.droidify.index

import com.looker.droidify.database.Database
import com.looker.droidify.utility.common.result.Result
import kotlinx.coroutines.CancellationException

/** Persists the outcome of a repository sync without changing the index metadata. */
internal object RepositorySyncState {

    fun recordResult(repositoryId: Long, result: Result<*>, timestamp: Long): Boolean {
        val error = when (result) {
            is Result.Success -> null
            is Result.Error -> errorMessage(result.exception)
        }
        return Database.RepositoryAdapter.recordSyncResult(
            id = repositoryId,
            lastSync = timestamp,
            lastError = error,
        )
    }

    fun recordException(repositoryId: Long, exception: Exception, timestamp: Long): Boolean {
        if (exception is CancellationException) return false
        return recordResult(repositoryId, Result.Error<Boolean>(exception), timestamp)
    }

    private fun errorMessage(exception: Throwable?): String =
        exception?.message?.takeIf { it.isNotBlank() }
            ?: exception?.javaClass?.simpleName?.takeIf { it.isNotBlank() }
            ?: "Unknown error"
}
