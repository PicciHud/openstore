package com.looker.droidify.service

import com.looker.droidify.BuildConfig
import com.looker.droidify.datastore.SettingsRepository
import com.looker.droidify.model.SelfUpdateRelease
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Runs one self-update check end to end: asks the [SelfUpdateChecker] and persists the outcome
 * (ETag, last check time, pending release). Both the manual check from Settings and the
 * periodic worker go through here, so the stored state stays consistent.
 */
@Singleton
class SelfUpdateManager @Inject constructor(
    private val checker: SelfUpdateChecker,
    private val settingsRepository: SettingsRepository,
) {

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
            data class Http(val code: Int) : Error
            data object InvalidResponse : Error
        }
    }

    /**
     * Runs one check. [installedVersionCode] defaults to the running app's version code; tests
     * pass their own.
     */
    suspend fun run(installedVersionCode: Long = BuildConfig.VERSION_CODE.toLong()): Outcome {
        val settings = settingsRepository.getInitial()
        return when (val result = checker.check(installedVersionCode, settings.selfUpdateEtag)) {
            is SelfUpdateChecker.Result.UpdateAvailable -> {
                val previous = settings.selfUpdatePendingRelease
                settingsRepository.setSelfUpdatePendingRelease(result.release)
                settingsRepository.setSelfUpdateEtag(result.etag)
                settingsRepository.setLastSelfUpdateCheck()
                Outcome.UpdateAvailable(
                    release = result.release,
                    isNew = previous?.versionCode != result.release.versionCode,
                )
            }

            is SelfUpdateChecker.Result.UpToDate -> {
                settingsRepository.setSelfUpdatePendingRelease(null)
                settingsRepository.setSelfUpdateEtag(result.etag)
                settingsRepository.setLastSelfUpdateCheck()
                Outcome.UpToDate
            }

            SelfUpdateChecker.Result.NotModified -> {
                settingsRepository.setLastSelfUpdateCheck()
                // The release data is unchanged, so a pending release is still the latest one.
                // It is dropped when the app was updated in the meantime and is no longer newer.
                val pending = settings.selfUpdatePendingRelease
                if (pending != null && pending.isNewerThan(installedVersionCode)) {
                    Outcome.UpdateAvailable(release = pending, isNew = false)
                } else {
                    if (pending != null) settingsRepository.setSelfUpdatePendingRelease(null)
                    Outcome.UpToDate
                }
            }

            SelfUpdateChecker.Result.Error.NoConnection -> Outcome.Error.NoConnection
            SelfUpdateChecker.Result.Error.Timeout -> Outcome.Error.Timeout
            is SelfUpdateChecker.Result.Error.Http -> Outcome.Error.Http(result.code)
            SelfUpdateChecker.Result.Error.InvalidResponse -> Outcome.Error.InvalidResponse
        }
    }
}
