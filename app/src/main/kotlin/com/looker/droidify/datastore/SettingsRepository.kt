package com.looker.droidify.datastore

import android.net.Uri
import com.looker.droidify.datastore.model.AutoSync
import com.looker.droidify.datastore.model.InstallerType
import com.looker.droidify.datastore.model.ProxyType
import com.looker.droidify.datastore.model.SelfUpdateInterval
import com.looker.droidify.datastore.model.Theme
import com.looker.droidify.model.SelfUpdateRelease
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.util.*
import kotlin.time.Duration

interface SettingsRepository {

    val data: Flow<Settings>

    suspend fun getInitial(): Settings

    suspend fun export(target: Uri)

    suspend fun import(target: Uri)

    suspend fun setLanguage(language: String)

    suspend fun enableIncompatibleVersion(enable: Boolean)

    suspend fun enableNotifyUpdates(enable: Boolean)

    suspend fun enableUnstableUpdates(enable: Boolean)

    suspend fun setTheme(theme: Theme)

    suspend fun setDynamicTheme(enable: Boolean)

    suspend fun setInstallerType(installerType: InstallerType)

    suspend fun setAutoUpdate(allow: Boolean)

    suspend fun setAutoSync(autoSync: AutoSync)

    suspend fun setProxyType(proxyType: ProxyType)

    suspend fun setProxyHost(proxyHost: String)

    suspend fun setProxyPort(proxyPort: Int)

    suspend fun setCleanUpInterval(interval: Duration)

    suspend fun setCleanupInstant()

    suspend fun setRbLogLastModified(date: Date)

    suspend fun setRbLogMirrorIndex(index: Int)

    suspend fun updateLastModifiedDownloadStats(date: Date)

    suspend fun toggleFavourites(packageName: String)

    suspend fun setRepoEnabled(repoId: Int, enabled: Boolean)

    fun getEnabledRepoIds(): Flow<Set<Int>>

    suspend fun isRepoEnabled(repoId: Int): Boolean

    suspend fun setDeleteApkOnInstall(enable: Boolean)

    suspend fun setDownloadStatisticsEnabled(enabled: Boolean)

    suspend fun clearDownloadStatsLastModified()

    suspend fun setRBLogsEnabled(enabled: Boolean)

    suspend fun clearRbLogLastModified()

    suspend fun setSelfUpdateEnabled(enabled: Boolean)

    suspend fun setSelfUpdateInterval(interval: SelfUpdateInterval)

    suspend fun setLastSelfUpdateCheck()

    suspend fun setSelfUpdateRateLimitReset(resetEpochMillis: Long?)

    suspend fun setSelfUpdateEtag(etag: String)

    suspend fun setSelfUpdatePendingRelease(release: SelfUpdateRelease?)

    /**
     * Records the outcome of one self-update check in a single atomic DataStore transaction:
     * ETag, pending release, last check time and, when [clearRateLimitReset], the rate-limit
     * backoff. A crash between the network answer and this call can no longer leave a partial
     * state behind.
     */
    suspend fun recordSelfUpdateCheckResult(
        etag: String,
        pendingRelease: SelfUpdateRelease?,
        clearRateLimitReset: Boolean,
    )
}

inline fun <T> SettingsRepository.get(crossinline block: suspend Settings.() -> T): Flow<T> {
    return data.map(block).distinctUntilChanged()
}
