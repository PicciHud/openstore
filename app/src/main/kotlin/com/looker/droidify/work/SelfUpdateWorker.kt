package com.looker.droidify.work

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.looker.droidify.R
import com.looker.droidify.datastore.SettingsRepository
import com.looker.droidify.datastore.model.SelfUpdateInterval
import com.looker.droidify.service.SelfUpdateManager
import com.looker.droidify.sync.SyncPreference
import com.looker.droidify.sync.toWorkConstraints
import com.looker.droidify.utility.common.Constants
import com.looker.droidify.utility.common.createNotificationChannel
import com.looker.droidify.utility.common.extension.notificationManager
import com.looker.droidify.utility.notifications.selfUpdateAvailableNotification
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlin.time.toJavaDuration
import kotlinx.coroutines.CancellationException

/**
 * Periodic self-update check. Scheduled only while the automatic checks are enabled; the
 * enabled flag is checked again here so a run that fires after the switch was turned off
 * never touches the network. The manual check from Settings does not go through this worker.
 */
@HiltWorker
class SelfUpdateWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters,
    private val settingsRepository: SettingsRepository,
    private val selfUpdateManager: SelfUpdateManager,
) : CoroutineWorker(context, workerParams) {

    companion object {
        private const val TAG = "SelfUpdateWorker"

        fun schedule(
            context: Context,
            interval: SelfUpdateInterval,
            initial: Boolean = false,
        ) {
            val workManager = WorkManager.getInstance(context)
            val policy = if (initial) {
                ExistingPeriodicWorkPolicy.KEEP
            } else {
                ExistingPeriodicWorkPolicy.UPDATE
            }
            val request = PeriodicWorkRequestBuilder<SelfUpdateWorker>(
                interval.duration.toJavaDuration(),
            )
                .setConstraints(SyncPreference(NetworkType.CONNECTED).toWorkConstraints())
                .build()
            workManager.enqueueUniquePeriodicWork(
                TAG,
                policy,
                request,
            )
            Log.i(
                TAG,
                "Periodic work enqueued with interval: ${interval.duration}, policy: $policy",
            )
        }

        fun removeSchedule(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(TAG)
            Log.i(TAG, "Periodic work cancelled")
        }
    }

    override suspend fun doWork(): Result {
        val settings = settingsRepository.getInitial()
        if (!settings.selfUpdateEnabled) {
            Log.i(TAG, "Automatic checks disabled, skipping")
            return Result.success()
        }
        if (!SelfUpdateManager.isAutomaticCheckDue(settings)) {
            Log.i(TAG, "Automatic check not due, skipping")
            return Result.success()
        }
        Log.i(TAG, "Running self-update check")
        val outcome = try {
            selfUpdateManager.runAutomatic()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // An unexpected failure must not mark the worker failed with no retry and no log:
            // report success and let the next periodic run try again.
            Log.e(TAG, "Self-update check threw unexpectedly", e)
            return Result.success()
        }
        if (outcome == null) {
            // The state changed while this worker was waiting for another check to finish.
            Log.i(TAG, "Automatic check skipped after state re-check")
            return Result.success()
        }
        return when (outcome) {
            is SelfUpdateManager.Outcome.UpdateAvailable -> {
                Log.i(TAG, "Update available: ${outcome.release.tagName}, new: ${outcome.isNew}")
                if (outcome.isNew) showNotification(outcome)
                Result.success()
            }

            SelfUpdateManager.Outcome.UpToDate -> {
                Log.i(TAG, "Up to date")
                Result.success()
            }

            is SelfUpdateManager.Outcome.Error -> {
                Log.i(TAG, "Check failed: $outcome")
                when (outcome) {
                    SelfUpdateManager.Outcome.Error.NoConnection,
                    SelfUpdateManager.Outcome.Error.Timeout -> Result.retry()

                    else -> {
                        // Retrying would hammer the API (rate limit) or refetch the same
                        // bad answer.
                        Result.success()
                    }
                }
            }
        }
    }

    private fun showNotification(outcome: SelfUpdateManager.Outcome.UpdateAvailable) {
        // A notification failure must never fail the check itself: catch and log instead.
        try {
            applicationContext.createNotificationChannel(
                id = Constants.NOTIFICATION_CHANNEL_SELF_UPDATE,
                name = applicationContext.getString(R.string.self_update_channel),
            )
            applicationContext.notificationManager?.notify(
                Constants.NOTIFICATION_ID_SELF_UPDATE,
                selfUpdateAvailableNotification(applicationContext, outcome.release),
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to post the self-update notification", e)
        }
    }
}
