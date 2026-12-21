package com.looker.droidify.ui.repository

import android.content.Context
import android.text.format.DateUtils
import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.R
import com.looker.droidify.model.Repository
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RepositoryStateFormatterTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `empty values use their explicit labels`() {
        assertEquals(
            context.getString(R.string.never),
            RepositoryStateFormatter.formatTimestamp(
                context,
                timestamp = 0L,
                emptyLabel = context.getString(R.string.never),
            ),
        )
        assertEquals(
            context.getString(R.string.unknown),
            RepositoryStateFormatter.formatTimestamp(
                context,
                timestamp = -1L,
                emptyLabel = context.getString(R.string.unknown),
            ),
        )
        assertEquals(
            context.getString(R.string.no_error),
            RepositoryStateFormatter.formatError(context, ""),
        )
        assertEquals(
            context.getString(R.string.no_error),
            RepositoryStateFormatter.formatError(context, "  "),
        )
    }

    @Test
    fun `an error message is preserved`() {
        assertEquals("HTTP 404", RepositoryStateFormatter.formatError(context, "HTTP 404"))
    }

    @Test
    fun `an old timestamp keeps the date and time format`() {
        val timestamp = 1_000_000_000_000L
        val expected = DateUtils.formatDateTime(
            context,
            timestamp,
            DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_DATE,
        )

        assertEquals(
            expected,
            RepositoryStateFormatter.formatTimestamp(context, timestamp, "unused"),
        )
    }

    @Test
    fun `list status gives never and error the right precedence`() {
        val repository = Repository.newRepository(
            address = "https://example.org/repo",
            fingerprint = "",
            authentication = "",
        )

        assertEquals(RepositorySyncStatus.NEVER, RepositoryStateFormatter.status(repository))
        assertEquals(
            RepositorySyncStatus.NEVER,
            RepositoryStateFormatter.status(repository.copy(lastError = "old error")),
        )
        assertEquals(
            RepositorySyncStatus.SUCCESS,
            RepositoryStateFormatter.status(repository.copy(lastSync = 1L)),
        )
        assertEquals(
            RepositorySyncStatus.ERROR,
            RepositoryStateFormatter.status(
                repository.copy(lastSync = 1L, lastError = "failed"),
            ),
        )
    }

    @Test
    fun `list status text includes the state and its value`() {
        val repository = Repository.newRepository(
            address = "https://example.org/repo",
            fingerprint = "",
            authentication = "",
        )
        assertEquals(
            context.getString(R.string.never_synced),
            RepositoryStateFormatter.formatListStatus(context, repository),
        )

        val success = repository.copy(lastSync = 1_000_000_000_000L)
        val date = DateUtils.formatDateTime(
            context,
            success.lastSync,
            DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_DATE,
        )
        assertEquals(
            context.getString(R.string.last_sync_FORMAT, date),
            RepositoryStateFormatter.formatListStatus(context, success),
        )

        val error = success.copy(lastError = "HTTP 404")
        assertEquals(
            context.getString(R.string.last_error_FORMAT, "HTTP 404"),
            RepositoryStateFormatter.formatListStatus(context, error),
        )
    }
}
