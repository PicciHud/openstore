package com.looker.droidify.ui.repository

import android.content.Context
import android.text.format.DateUtils
import com.looker.droidify.model.Repository
import com.looker.droidify.R.string as stringRes

internal enum class RepositorySyncStatus { NEVER, SUCCESS, ERROR }

/** Formats the local sync state shown on the repository page and in the list. */
internal object RepositoryStateFormatter {

    fun status(repository: Repository): RepositorySyncStatus = when {
        repository.lastSync <= 0L -> RepositorySyncStatus.NEVER
        repository.lastError.isNotBlank() -> RepositorySyncStatus.ERROR
        else -> RepositorySyncStatus.SUCCESS
    }

    fun formatListStatus(context: Context, repository: Repository): String =
        when (status(repository)) {
            RepositorySyncStatus.NEVER -> context.getString(stringRes.never_synced)
            RepositorySyncStatus.SUCCESS -> context.getString(
                stringRes.last_sync_FORMAT,
                formatTimestamp(
                    context,
                    repository.lastSync,
                    context.getString(stringRes.never),
                ),
            )
            RepositorySyncStatus.ERROR -> context.getString(
                stringRes.last_error_FORMAT,
                formatError(context, repository.lastError),
            )
        }

    fun formatTimestamp(context: Context, timestamp: Long, emptyLabel: String): String {
        if (timestamp <= 0L) return emptyLabel
        val flags = if (DateUtils.isToday(timestamp)) {
            DateUtils.FORMAT_SHOW_TIME
        } else {
            DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_DATE
        }
        return DateUtils.formatDateTime(context, timestamp, flags)
    }

    fun formatError(context: Context, error: String): String =
        error.ifBlank { context.getString(stringRes.no_error) }
}
