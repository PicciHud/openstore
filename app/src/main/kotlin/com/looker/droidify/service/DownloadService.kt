package com.looker.droidify.service

import android.app.PendingIntent
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.util.Log
import androidx.annotation.MainThread
import androidx.core.app.NotificationCompat
import androidx.core.net.toUri
import com.looker.droidify.BuildConfig
import com.looker.droidify.MainActivity
import com.looker.droidify.R.string.connection_error_DESC
import com.looker.droidify.R.string.could_not_download_FORMAT
import com.looker.droidify.R.string.could_not_validate_FORMAT
import com.looker.droidify.R.string.http_error_DESC
import com.looker.droidify.R.string.io_error_DESC
import com.looker.droidify.R.string.socket_error_DESC
import com.looker.droidify.R.string.unknown_error_DESC
import com.looker.droidify.data.model.toPackageName
import com.looker.droidify.datastore.SettingsRepository
import com.looker.droidify.datastore.model.InstallerType
import com.looker.droidify.installer.InstallManager
import com.looker.droidify.installer.model.InstallItem
import com.looker.droidify.installer.model.InstallState
import com.looker.droidify.model.Release
import com.looker.droidify.model.Repository
import com.looker.droidify.network.DataSize
import com.looker.droidify.network.Downloader
import com.looker.droidify.network.NetworkResponse
import com.looker.droidify.network.header.authentication
import com.looker.droidify.network.percentBy
import com.looker.droidify.network.validation.ValidationResult
import com.looker.droidify.utility.common.Constants
import com.looker.droidify.utility.common.SdkCheck
import com.looker.droidify.utility.common.cache.Cache
import com.looker.droidify.utility.common.cache.SessionApkCache
import com.looker.droidify.utility.common.createNotificationChannel
import com.looker.droidify.utility.common.extension.notificationManager
import com.looker.droidify.utility.common.extension.startForegroundSafe
import com.looker.droidify.utility.common.extension.startServiceCompat
import com.looker.droidify.utility.common.extension.stopForegroundCompat
import com.looker.droidify.utility.common.extension.toPendingIntent
import com.looker.droidify.utility.common.log
import com.looker.droidify.utility.notifications.createInstallNotification
import com.looker.droidify.utility.notifications.installNotification
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import java.io.IOException
import java.text.NumberFormat
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.looker.droidify.R.string as stringRes

@AndroidEntryPoint
class DownloadService : ConnectionService<DownloadService.Binder>() {
    companion object {
        private const val ACTION_CANCEL = "${BuildConfig.APPLICATION_ID}.intent.action.CANCEL"
        private const val NOTIFICATION_UPDATE_SAMPLING = 400L
    }

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var downloader: Downloader

    @Inject
    lateinit var installer: InstallManager

    sealed class State(val packageName: String) {
        data object Idle : State("")
        data class Connecting(val name: String) : State(name)
        data class Downloading(val name: String, val read: DataSize, val total: DataSize?) : State(
            name,
        )

        data class Error(val name: String) : State(name)
        data class Cancel(val name: String) : State(name)

        class Success(val installItem: InstallItem) : State(installItem.packageName.name)
    }

    data class DownloadState(
        val currentItem: State = State.Idle,
        val queue: List<String> = emptyList(),
    ) {
        infix fun isDownloading(packageName: String): Boolean =
            currentItem.packageName == packageName && (
                currentItem is State.Connecting || currentItem is State.Downloading
                )

        infix fun isComplete(packageName: String): Boolean =
            currentItem.packageName == packageName && (
                currentItem is State.Error ||
                    currentItem is State.Cancel ||
                    currentItem is State.Success ||
                    currentItem is State.Idle
                )

        internal fun queued(packageName: String): DownloadState = copy(
            currentItem = if (currentItem.packageName == packageName) State.Idle else currentItem,
            queue = (queue - packageName) + packageName,
        )

        internal fun cancelled(packageName: String): DownloadState =
            if (currentItem.packageName != packageName && isDownloading(currentItem.packageName)) {
                copy(queue = queue - packageName)
            } else {
                withItem(State.Cancel(packageName))
            }

        /** The state with [item] as the current one, which leaves the queue. */
        internal fun withItem(item: State): DownloadState =
            copy(currentItem = item, queue = queue - item.packageName)
    }

    private val _downloadState = MutableStateFlow(DownloadState())
    private val readyDownloads = ReadyDownloads(_downloadState)

    private class Task(
        val packageName: String,
        val name: String,
        val release: Release,
        val url: String,
        val authentication: String,
        val isUpdate: Boolean = false,
        val manualRetry: Boolean,
        val unarchiveId: Int?,
    ) {
        val notificationTag: String
            get() = "download-$packageName"
    }

    private var started = false
    private var foregroundFailed = false
    private val queue = DownloadQueue(
        scope = lifecycleScope,
        packageName = Task::packageName,
        onIdle = {
            if (started) {
                started = false
                stopForegroundCompat()
            }
        },
        download = ::handleDownload,
    )

    inner class Binder : android.os.Binder() {
        val downloadState = _downloadState.asStateFlow()

        /** Only the page for the downloaded app can start its installation. */
        fun takeForInstall(pagePackageName: String, success: State.Success): Boolean =
            readyDownloads.take(pagePackageName, success)

        @MainThread
        fun enqueue(
            packageName: String,
            name: String,
            repository: Repository,
            release: Release,
            isUpdate: Boolean = false,
            manualRetry: Boolean = false,
            unarchiveId: Int? = null,
        ) {
            val task = Task(
                packageName = packageName,
                name = name,
                release = release,
                url = release.getDownloadUrl(repository),
                authentication = repository.authentication,
                isUpdate = isUpdate,
                manualRetry = manualRetry,
                unarchiveId = unarchiveId,
            )
            notificationManager?.cancel(
                task.notificationTag,
                Constants.NOTIFICATION_ID_DOWNLOADING,
            )
            queue.enqueue(task)
            _downloadState.update { it.queued(packageName) }
        }

        @MainThread
        fun cancel(packageName: String) {
            if (queue.cancel(packageName)) _downloadState.update { it.cancelled(packageName) }
        }
    }

    private val binder = Binder()
    override fun onBind(intent: Intent): Binder = binder

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()

        createNotificationChannel(
            id = Constants.NOTIFICATION_CHANNEL_DOWNLOADING,
            name = getString(stringRes.downloading),
        )
        createNotificationChannel(
            id = Constants.NOTIFICATION_CHANNEL_INSTALL,
            name = getString(stringRes.install),
        )

        lifecycleScope.launch {
            _downloadState
                .filter { it.currentItem is State.Downloading }
                .sample(NOTIFICATION_UPDATE_SAMPLING.milliseconds)
                .collectLatest {
                    val latest = _downloadState.value.currentItem
                    if (latest is State.Downloading) publishForegroundState(latest)
                }
        }
    }

    override fun onTimeout(startId: Int) {
        super.onTimeout(startId)
        cancelAll()
        stopSelf()
    }

    override fun onDestroy() {
        super.onDestroy()
        cancelAll()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            val task = queue.current
            if (task == null) stopSelf() else binder.cancel(task.packageName)
        } else {
            val promoted = startForegroundSafe(
                id = Constants.NOTIFICATION_ID_DOWNLOADING,
                notification = stateNotificationBuilder
                    .setContentTitle(getString(stringRes.downloading_FORMAT, ""))
                    .setContentText(getString(stringRes.connecting))
                    .setDownloadProgress(null)
                    .build(),
            )
            if (!promoted) {
                handleForegroundDenied()
                return START_NOT_STICKY
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun cancelAll() {
        val task = queue.current
        queue.cancelAll()
        _downloadState.update { state ->
            DownloadState(task?.let { State.Cancel(it.packageName) } ?: state.currentItem)
        }
    }

    private fun showErrorNotification(
        task: Task,
        titleRes: Int,
        description: String?,
    ) {
        val intent = Intent(this, MainActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .setData("package:${task.packageName}".toUri())
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            .toPendingIntent(this)
        notificationManager?.notify(
            task.notificationTag,
            Constants.NOTIFICATION_ID_DOWNLOADING,
            NotificationCompat
                .Builder(this, Constants.NOTIFICATION_CHANNEL_DOWNLOADING)
                .setAutoCancel(true)
                .setSmallIcon(android.R.drawable.stat_notify_error)
                .setColor(Color.GREEN)
                .setOnlyAlertOnce(true)
                .setContentIntent(intent)
                .setContentTitle(getString(titleRes, task.name))
                .setContentText(description)
                .build(),
        )
    }

    private fun showNotificationInstall(task: Task, token: String) {
        val intent = Intent(this, MainActivity::class.java)
            .setAction(MainActivity.ACTION_INSTALL)
            .setData("package:${task.packageName}".toUri())
            .putExtra(MainActivity.EXTRA_DOWNLOAD_TOKEN, token)
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val notification = createInstallNotification(
            appName = task.name,
            state = InstallState.Pending,
            autoCancel = true,
        ) {
            setContentIntent(
                PendingIntent.getActivity(
                    this@DownloadService,
                    0,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
        }
        notificationManager?.installNotification(
            packageName = task.packageName,
            notification = notification,
        )
    }

    private suspend fun publishSuccess(task: Task, installerType: InstallerType) {
        // Do not hand a different installer a reference into the wrong cache.
        if (installerType != settingsRepository.getInitial().installerType) {
            updateCurrentState(State.Cancel(task.packageName))
            return
        }
        val item = InstallItem(
            packageName = task.packageName.toPackageName(),
            installFileName = task.release.cacheFileName,
            appName = task.name,
            unarchiveId = task.unarchiveId,
        )
        val token = installer.requests.publish(item, installerType)
        val autoInstallWithSessionInstaller =
            SdkCheck.canAutoInstall(task.release.targetSdkVersion) &&
                installerType == InstallerType.SESSION &&
                task.isUpdate
        val installNow = installerType == InstallerType.ROOT ||
            installerType == InstallerType.SHIZUKU ||
            autoInstallWithSessionInstaller
        readyDownloads.publish(item, taken = installNow || task.unarchiveId != null)
        // The unarchive worker submits its own request after observing success.
        if (task.unarchiveId != null) return
        if (installNow) installer install item else showNotificationInstall(task, token)
    }

    private val stateNotificationBuilder by lazy {
        NotificationCompat
            .Builder(this, Constants.NOTIFICATION_CHANNEL_DOWNLOADING)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setColor(Color.GREEN)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            // Android 16 and later can show it as a Live Update (status bar chip, lock screen),
            // unless the user turned Live Updates off for the app. Other versions ignore it.
            .setRequestPromotedOngoing(true)
            .addAction(
                0,
                getString(stringRes.cancel),
                PendingIntent.getService(
                    this,
                    0,
                    Intent(this, this::class.java).setAction(ACTION_CANCEL),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
    }

    private fun publishForegroundState(state: State) {
        if (foregroundFailed) return
        val task = queue.current ?: return
        if (task.packageName != state.packageName) return
        val notification = stateNotificationBuilder.downloadingNotificationContent(state, task.name)
        if (notification == null) {
            log("Invalid Download State: $state", "DownloadService", Log.ERROR)
            return
        }

        val promoted = startForegroundSafe(
            id = Constants.NOTIFICATION_ID_DOWNLOADING,
            notification = notification.build(),
        )
        if (!promoted) handleForegroundDenied()
    }

    private fun handleForegroundDenied() {
        if (foregroundFailed) return
        foregroundFailed = true
        notifyUpdatesPending()
        cancelAll()
        stopForegroundCompat()
    }

    private fun notifyUpdatesPending() {
        notificationManager?.notify(
            Constants.NOTIFICATION_ID_DOWNLOADING,
            NotificationCompat
                .Builder(this, Constants.NOTIFICATION_CHANNEL_DOWNLOADING)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setColor(Color.GREEN)
                .setAutoCancel(true)
                .setContentTitle(getString(stringRes.updates))
                .setContentText(getString(stringRes.tap_to_resume_updates))
                .setContentIntent(
                    Intent(this, MainActivity::class.java)
                        .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        .toPendingIntent(this),
                )
                .build(),
        )
    }

    private fun NotificationCompat.Builder.downloadingNotificationContent(
        state: State,
        name: String,
    ): NotificationCompat.Builder? {
        return when (state) {
            is State.Connecting -> {
                setContentTitle(getString(stringRes.downloading_FORMAT, name))
                setContentText(getString(stringRes.connecting))
                setDownloadProgress(null)
            }

            is State.Downloading -> {
                setContentTitle(getString(stringRes.downloading_FORMAT, name))
                if (state.total != null) {
                    setContentText("${state.read} / ${state.total}")
                    setDownloadProgress(state.read.value percentBy state.total.value)
                } else {
                    setContentText(state.read.toString())
                    setDownloadProgress(null)
                }
            }

            else -> null
        }
    }

    /**
     * Download progress in percent, or null while it is unknown. Android 16 and later get a
     * ProgressStyle, which a Live Update requires, and the percentage as the text of the status bar
     * chip; earlier versions keep the classic progress bar.
     */
    private fun NotificationCompat.Builder.setDownloadProgress(
        percent: Int?,
    ): NotificationCompat.Builder {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            setStyle(
                NotificationCompat.ProgressStyle()
                    .setProgressSegments(listOf(NotificationCompat.ProgressStyle.Segment(100)))
                    .setProgressIndeterminate(percent == null)
                    .setProgress(percent ?: 0),
            )
            setShortCriticalText(percent?.let { NumberFormat.getPercentInstance().format(it / 100.0) })
        } else {
            setProgress(100, percent ?: 0, percent == null)
        }
        return this
    }

    private suspend fun handleDownload(task: Task) {
        val installerType = settingsRepository.getInitial().installerType
        val session = installerType == InstallerType.SESSION
        val fileName = task.release.cacheFileName
        if (!Cache.isReleaseFileName(fileName) ||
            (session && !installer.checkSessions(task.packageName, task.manualRetry))
        ) {
            updateCurrentState(State.Cancel(task.packageName))
            return
        }
        installer.requests.forget(task.packageName)
        val releaseFile = try {
            withContext(Dispatchers.IO) {
                if (session) SessionApkCache.current(this@DownloadService).file(fileName)
                else Cache.getReleaseFile(this@DownloadService, fileName)
            }
        } catch (_: IOException) {
            updateCurrentState(State.Error(task.packageName))
            showErrorNotification(task, could_not_download_FORMAT, getString(io_error_DESC))
            return
        }
        val validator = ReleaseFileValidator(this, task.packageName, task.release)
        val cached = withContext(Dispatchers.IO) {
            if (session) SessionApkCache.reusable(releaseFile, validator) else releaseFile.isFile
        }
        if (cached) {
            publishSuccess(task, installerType)
            return
        }
        if (!started) {
            started = true
            startServiceCompat()
        }
        val connectionState = State.Connecting(task.packageName)
        updateCurrentState(connectionState)
        with(stateNotificationBuilder) {
            setWhen(System.currentTimeMillis())
            setContentIntent(createNotificationIntent(task.packageName))
        }
        publishForegroundState(connectionState)
        currentCoroutineContext().ensureActive()
        val target = try {
            withContext(Dispatchers.IO) {
                val partial = Cache.getPartialReleaseFile(this@DownloadService, task.release.cacheFileName)
                // The downloader resumes any non-empty target with a Range request.
                if (session && partial.exists()) partial.outputStream().use { }
                partial
            }
        } catch (_: IOException) {
            updateCurrentState(State.Error(task.packageName))
            showErrorNotification(task, could_not_download_FORMAT, getString(io_error_DESC))
            return
        }
        downloadFile(task, target, releaseFile, validator, installerType)
    }

    private fun createNotificationIntent(packageName: String): PendingIntent? =
        Intent(this, MainActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .setData("package:$packageName".toUri())
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .toPendingIntent(this)

    private suspend fun downloadFile(
        task: Task,
        target: File,
        releaseFile: File,
        validator: ReleaseFileValidator,
        installerType: InstallerType,
    ) {
        val response = downloader.downloadToFile(
            url = task.url,
            target = target,
            headers = {
                if (task.authentication.isNotEmpty()) authentication(task.authentication)
                if (installerType == InstallerType.SESSION) set("Cache-Control", "no-cache")
            },
        ) { read, total ->
            // The callback runs on IO. Never overwrite a cancellation or a queued retry.
            val context = currentCoroutineContext()
            _downloadState.update { state ->
                if (context.isActive && state.isDownloading(task.packageName)) {
                    state.copy(currentItem = State.Downloading(task.packageName, read, total))
                } else {
                    state
                }
            }
        }

        when (response) {
            is NetworkResponse.Success -> {
                val result = validator.validate(target)
                if (result is ValidationResult.Invalid) {
                    target.delete()
                    updateCurrentState(State.Error(task.packageName))
                    showErrorNotification(task, could_not_validate_FORMAT, result.message)
                    return
                }
                if (!withContext(Dispatchers.IO) { moveFile(target, releaseFile) }) {
                    target.delete()
                    updateCurrentState(State.Error(task.packageName))
                    showErrorNotification(
                        task,
                        could_not_download_FORMAT,
                        getString(io_error_DESC),
                    )
                    return
                }
                publishSuccess(task, installerType)
            }

            is NetworkResponse.Error -> {
                updateCurrentState(State.Error(task.packageName))
                val description = when (response) {
                    is NetworkResponse.Error.ConnectionTimeout -> getString(connection_error_DESC)

                    is NetworkResponse.Error.Http -> {
                        target.delete()
                        getString(http_error_DESC, "HTTP ${response.statusCode}")
                    }

                    is NetworkResponse.Error.IO -> getString(io_error_DESC)
                    is NetworkResponse.Error.SocketTimeout -> getString(socket_error_DESC)
                    is NetworkResponse.Error.Unknown -> getString(unknown_error_DESC)
                }
                showErrorNotification(task, could_not_download_FORMAT, description)
            }
        }
    }

    private fun updateCurrentState(state: State) {
        _downloadState.update { it.withItem(state) }
    }
}

/**
 * Moves [source] to [destination], replacing it. Falls back to copy and delete when a rename is
 * not possible. Returns false if [destination] could not be written.
 */
internal fun moveFile(source: File, destination: File): Boolean {
    if (source.renameTo(destination)) return true
    return try {
        source.copyTo(destination, overwrite = true)
        source.delete()
        true
    } catch (e: IOException) {
        destination.delete()
        false
    }
}
