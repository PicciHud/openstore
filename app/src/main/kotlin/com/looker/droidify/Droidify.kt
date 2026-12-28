package com.looker.droidify

import android.app.Application
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.asImage
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.intercept.Interceptor
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.ImageResult
import coil3.request.SuccessResult
import coil3.request.crossfade
import com.looker.droidify.content.ProductPreferences
import com.looker.droidify.database.Database
import com.looker.droidify.database.deleteLegacyRoomData
import com.looker.droidify.datastore.SettingsRepository
import com.looker.droidify.datastore.deleteCustomButtonsFile
import com.looker.droidify.datastore.get
import com.looker.droidify.index.RepositoryUpdater
import com.looker.droidify.installer.InstallManager
import com.looker.droidify.network.Downloader
import com.looker.droidify.receivers.InstalledAppReceiver
import com.looker.droidify.service.SelfUpdateManager
import com.looker.droidify.service.SyncService
import com.looker.droidify.utility.common.cache.Cache
import com.looker.droidify.utility.reportLauncherShortcuts
import com.looker.droidify.utility.common.extension.getDrawableCompat
import com.looker.droidify.utility.common.log
import com.looker.droidify.utility.common.extension.getInstalledPackagesCompat
import com.looker.droidify.utility.extension.toInstalledItem
import com.looker.droidify.work.CleanUpWorker
import com.looker.droidify.work.SelfUpdateWorker
import dagger.hilt.android.HiltAndroidApp
import okhttp3.OkHttpClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectIndexed
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.time.Duration.Companion.INFINITE

@HiltAndroidApp
class Droidify : Application(), SingletonImageLoader.Factory, Configuration.Provider {

    private val parentJob = SupervisorJob()
    private val appScope = CoroutineScope(Dispatchers.IO + parentJob)

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var selfUpdateManager: SelfUpdateManager

    @Inject
    lateinit var installer: InstallManager

    @Inject
    lateinit var downloader: Downloader

    @Inject
    lateinit var httpClient: OkHttpClient

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var preferences: DataStore<Preferences>

    internal lateinit var startupTheme: StateFlow<StartupTheme?>
        private set

    override fun onCreate() {
        super.onCreate()

        // Overlap the first DataStore read with database and package initialization.
        startupTheme = settingsRepository.data.startupTheme(appScope)
        val databaseUpdated = Database.init(this)
        ProductPreferences.init(this, appScope)
        RepositoryUpdater.init(appScope, downloader)
        listenApplications()
        checkLanguage()
        updatePreference()
        appScope.launch { selfUpdateManager.reconcilePendingRelease() }
        // Shortcut publication does bitmap and Binder work: off the main thread, once per
        // process, and it skips the write when the live shortcuts are already current.
        appScope.launch { reportLauncherShortcuts(this@Droidify) }
        appScope.launch { installer() }
        appScope.launch {
            try {
                deleteLegacyRoomData(this@Droidify, preferences)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                log("Legacy Room cleanup failed: $e", "Droidify", Log.WARN)
            }
            deleteCustomButtonsFile(this@Droidify)
        }
        if (databaseUpdated) {
            appScope.launch {
                SyncService.forceSyncAll(applicationContext)
            }
        }
    }

    fun forceRepositorySync() {
        appScope.launch {
            settingsRepository.clearRbLogLastModified()
            // Download stats are kept: the next run already fetches the months since the last
            // download, and clearing them would fetch every month since December 2024 (R-33).
            SyncService.forceSyncAll(applicationContext)
        }
    }

    private fun listenApplications() {
        appScope.launch {
            // PackageManager and the database write are blocking: keep them off the main thread.
            // The Installed list observes Subject.Products, so it refreshes when putAll notifies;
            // until then it shows the previous process state, written by the same transaction.
            val installedItems = packageManager
                .getInstalledPackagesCompat()
                ?.map { it.toInstalledItem() }
            if (installedItems != null) {
                Database.InstalledAdapter.putAll(installedItems)
            }
            ContextCompat.registerReceiver(
                this@Droidify,
                InstalledAppReceiver(packageManager, settingsRepository),
                IntentFilter().apply {
                    addAction(Intent.ACTION_PACKAGE_ADDED)
                    addAction(Intent.ACTION_PACKAGE_REMOVED)
                    addDataScheme("package")
                },
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
    }

    private fun checkLanguage() {
        appScope.launch {
            val lastSetLanguage = settingsRepository.getInitial().language
            val systemSetLanguage = AppCompatDelegate.getApplicationLocales().toLanguageTags()
            if (systemSetLanguage != lastSetLanguage && lastSetLanguage != "system") {
                settingsRepository.setLanguage(systemSetLanguage)
            }
        }
    }

    private fun updatePreference() {
        appScope.launch {
            launch {
                settingsRepository.get { unstableUpdate }.drop(1).collect {
                    SyncService.forceSyncAll(applicationContext)
                }
            }
            launch {
                settingsRepository.get { autoSync }.collectIndexed { index, syncMode ->
                    // Don't update sync job on initial collect
                    SyncService.Job.schedule(applicationContext, index > 0, syncMode)
                }
            }
            launch {
                settingsRepository.get { cleanUpInterval }.collect {
                    if (it == INFINITE) {
                        CleanUpWorker.removeAllSchedules(applicationContext)
                    } else {
                        CleanUpWorker.scheduleCleanup(applicationContext, it)
                    }
                }
            }
            launch {
                settingsRepository.get { selfUpdateEnabled to selfUpdateInterval }
                    .collect { (enabled, interval) ->
                        if (enabled) {
                            // Reconcile a saved change even if the previous process stopped
                            // between writing the preference and updating WorkManager.
                            SelfUpdateWorker.schedule(applicationContext, interval)
                        } else {
                            SelfUpdateWorker.removeSchedule(applicationContext)
                        }
                    }
            }
        }
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val memoryCache = MemoryCache.Builder()
            .maxSizePercent(context, 0.25)
            .build()

        val diskCache = DiskCache.Builder()
            .directory(Cache.getImagesDir(this))
            .maxSizePercent(0.05)
            .build()

        return ImageLoader.Builder(this)
            .memoryCache(memoryCache)
            .diskCache(diskCache)
            .error(getDrawableCompat(R.drawable.ic_cannot_load).asImage())
            .crossfade(350)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { httpClient }))
                add(FallbackIconInterceptor())
            }
            .build()
    }
}

private class FallbackIconInterceptor : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val request = chain.request
        val result = chain.proceed()

        if (result is SuccessResult) return result

        val url = request.data as? String ?: return result
        val fallback = url.replaceAfterLast('/', "icon.png")
        // Repository logos already use icon.png.
        if (fallback == url) return result
        return chain.withRequest(request.newBuilder().data(fallback).build()).proceed()
    }
}
