package com.looker.droidify.service

import com.looker.droidify.BuildConfig
import com.looker.droidify.datastore.Settings
import com.looker.droidify.datastore.SettingsRepository
import com.looker.droidify.model.SelfUpdateRelease
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * Runs one self-update check end to end: asks the [SelfUpdateChecker] and persists the outcome
 * (ETag, last check time, pending release). Both the manual check from Settings and the
 * periodic worker go through here, so the stored state stays consistent.
 */
@OptIn(ExperimentalTime::class)
@Singleton
class SelfUpdateManager @Inject constructor(
    private val checker: SelfUpdateChecker,
    private val settingsRepository: SettingsRepository,
) {

    private val mutex = Mutex()
    private val completedGeneration = AtomicLong()

    sealed interface Outcome {
        /**
         * A release newer than the installed app. [isNew] is false when the same release was
         * already found by a previous check, so a notifier must not alert again.
         */
        data class UpdateAvailable(val release: SelfUpdateRelease, val isNew: Boolean) : Outcome

        data object UpToDate : Outcome

        sealed interface Error : Outcome {
            data object NoConnection : Error
            data object Timeout : Error
            data class Http(val code: Int, val rateLimitReset: Long? = null) : Error
            data object InvalidResponse : Error
        }
    }

    /**
     * Runs a manual check, even when automatic checks are disabled or not due yet. Calls are
     * serialized with automatic checks; [installedVersionCode] defaults to the running app's
     * version code and tests pass their own.
     */
    suspend fun run(installedVersionCode: Long = BuildConfig.VERSION_CODE.toLong()): Outcome =
        mutex.withLock {
            runLockedAndRecord(installedVersionCode, settingsRepository.getInitial())
        }

    /**
     * Runs an automatic check only when enabled and due, returning null when it is skipped.
     * The due check and completion generation are evaluated inside the same lock as the request:
     * a worker that waited for any completed check, including a failed one, does not immediately
     * repeat it. A later worker call follows the normal due and retry rules.
     */
    suspend fun runAutomatic(
        installedVersionCode: Long = BuildConfig.VERSION_CODE.toLong(),
    ): Outcome? {
        val generationAtCall = completedGeneration.get()
        return mutex.withLock {
            if (completedGeneration.get() != generationAtCall) {
                return@withLock null
            }
            val settings = settingsRepository.getInitial()
            if (!settings.selfUpdateEnabled || !isAutomaticCheckDue(settings)) {
                return@withLock null
            }
            runLockedAndRecord(installedVersionCode, settings)
        }
    }

    /** Records normal outcomes and exceptional failures, but not cancellation, for waiting calls. */
    private suspend fun runLockedAndRecord(
        installedVersionCode: Long,
        settings: Settings,
    ): Outcome {
        try {
            val outcome = runLocked(installedVersionCode, settings)
            completedGeneration.incrementAndGet()
            return outcome
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            completedGeneration.incrementAndGet()
            throw e
        }
    }

    /** Drops a stored release when the running app is already at least that recent. */
    suspend fun reconcilePendingRelease(
        installedVersionCode: Long = BuildConfig.VERSION_CODE.toLong(),
    ) {
        mutex.withLock {
            val pending = settingsRepository.getInitial().selfUpdatePendingRelease
            if (pending != null && !pending.isNewerThan(installedVersionCode)) {
                settingsRepository.setSelfUpdatePendingRelease(null)
            }
        }
    }

    private suspend fun runLocked(
        installedVersionCode: Long,
        settings: Settings,
    ): Outcome {
        val sanitizedEtag = SelfUpdateChecker.sanitizeEtag(settings.selfUpdateEtag)
        if (sanitizedEtag != settings.selfUpdateEtag) {
            settingsRepository.setSelfUpdateEtag(sanitizedEtag)
        }
        val result = checker.check(installedVersionCode, sanitizedEtag)
        // Every non-error outcome is recorded in one atomic DataStore transaction (backlog 08).
        val outcome = when (result) {
            is SelfUpdateChecker.Result.UpdateAvailable -> {
                val previous = settings.selfUpdatePendingRelease
                settingsRepository.recordSelfUpdateCheckResult(
                    etag = result.etag,
                    pendingRelease = result.release,
                    clearRateLimitReset = true,
                )
                Outcome.UpdateAvailable(
                    release = result.release,
                    isNew = previous?.versionCode != result.release.versionCode,
                )
            }

            is SelfUpdateChecker.Result.UpToDate -> {
                settingsRepository.recordSelfUpdateCheckResult(
                    etag = result.etag,
                    pendingRelease = null,
                    clearRateLimitReset = true,
                )
                Outcome.UpToDate
            }

            SelfUpdateChecker.Result.NotModified -> {
                // The release data is unchanged, so a pending release is still the latest one.
                // It is dropped when the app was updated in the meantime and is no longer newer.
                val pending = settings.selfUpdatePendingRelease
                if (pending != null && pending.isNewerThan(installedVersionCode)) {
                    settingsRepository.recordSelfUpdateCheckResult(
                        etag = sanitizedEtag,
                        pendingRelease = pending,
                        clearRateLimitReset = true,
                    )
                    Outcome.UpdateAvailable(release = pending, isNew = false)
                } else {
                    settingsRepository.recordSelfUpdateCheckResult(
                        etag = sanitizedEtag,
                        pendingRelease = null,
                        clearRateLimitReset = true,
                    )
                    Outcome.UpToDate
                }
            }

            SelfUpdateChecker.Result.Error.NoConnection -> Outcome.Error.NoConnection
            SelfUpdateChecker.Result.Error.Timeout -> Outcome.Error.Timeout
            is SelfUpdateChecker.Result.Error.Http -> {
                if (result.rateLimitReset != null) {
                    settingsRepository.setSelfUpdateRateLimitReset(result.rateLimitReset)
                }
                Outcome.Error.Http(result.code, result.rateLimitReset)
            }
            SelfUpdateChecker.Result.Error.InvalidResponse -> Outcome.Error.InvalidResponse
        }
        return outcome
    }

    companion object {
        /**
         * True when no backoff is active and either no successful check exists or the interval
         * has elapsed.
         */
        internal fun isAutomaticCheckDue(
            settings: Settings,
            now: Instant = Clock.System.now(),
        ): Boolean {
            val nowMillis = now.toEpochMilliseconds()
            val rateLimitReset = settings.selfUpdateRateLimitReset
            if (rateLimitReset != null && nowMillis < rateLimitReset) return false
            val lastCheck = settings.lastSelfUpdateCheck ?: return true
            val elapsed = nowMillis - lastCheck.toEpochMilliseconds()
            return elapsed >= settings.selfUpdateInterval.duration.inWholeMilliseconds
        }
    }
}
