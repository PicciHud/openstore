package com.looker.droidify.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import android.view.ContextThemeWrapper
import androidx.core.app.NotificationCompat
import androidx.fragment.app.Fragment
import androidx.work.NetworkType
import com.looker.droidify.BuildConfig
import com.looker.droidify.R
import com.looker.droidify.content.ProductPreferences
import com.looker.droidify.database.Database
import com.looker.droidify.datastore.SettingsRepository
import com.looker.droidify.datastore.model.AutoSync
import com.looker.droidify.index.RepositoryUpdater
import com.looker.droidify.index.SyncMetrics
import com.looker.droidify.installer.installers.isShizukuAlive
import com.looker.droidify.installer.installers.isShizukuGranted
import com.looker.droidify.installer.installers.isSuiAvailable
import com.looker.droidify.installer.installers.shizukuBlocksAutoUpdate
import com.looker.droidify.model.ProductItem
import com.looker.droidify.model.Repository
import com.looker.droidify.network.DataSize
import com.looker.droidify.network.percentBy
import com.looker.droidify.receivers.CopyErrorReceiver
import com.looker.droidify.sync.SyncPreference
import com.looker.droidify.sync.toJobNetworkType
import com.looker.droidify.utility.common.Constants
import com.looker.droidify.utility.common.SdkCheck
import com.looker.droidify.utility.common.createNotificationChannel
import com.looker.droidify.utility.common.extension.getColorFromAttr
import com.looker.droidify.utility.common.extension.jobScheduler
import com.looker.droidify.utility.common.extension.notificationManager
import com.looker.droidify.utility.common.extension.startForegroundSafe
import com.looker.droidify.utility.common.extension.startServiceCompat
import com.looker.droidify.utility.common.extension.stopForegroundCompat
import com.looker.droidify.utility.common.log
import com.looker.droidify.utility.common.result.Result
import com.looker.droidify.utility.extension.startUpdate
import com.looker.droidify.utility.notifications.shizukuAutoUpdateBlockedNotification
import com.looker.droidify.utility.notifications.updatesAvailableNotification
import com.looker.droidify.work.DownloadStatsWorker
import com.looker.droidify.work.RBLogWorker
import dagger.hilt.android.AndroidEntryPoint
import java.lang.ref.WeakReference
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.R as AndroidR
import com.looker.droidify.R.string as stringRes
import com.looker.droidify.R.style as styleRes
import kotlinx.coroutines.Job as CoroutinesJob

@AndroidEntryPoint
class SyncService : ConnectionService<SyncService.Binder>() {

    companion object {
        private const val MAX_PROGRESS = 100

        private const val NOTIFICATION_UPDATE_SAMPLING = 400L
        private const val PROGRESS_INTERVAL = 100L

        private const val ACTION_CANCEL = "${BuildConfig.APPLICATION_ID}.intent.action.CANCEL"

        private val syncing = MutableStateFlow(false)
        val isSyncing = syncing.asStateFlow()
        val syncState = MutableSharedFlow<State>()

        var autoUpdating = false
        var autoUpdateStartedFor: List<String> = emptyList()

        fun forceSyncAll(context: Context) {
            Database.RepositoryAdapter.clearIndexValidators()
            Connection(
                SyncService::class.java,
                onBind = { connection, binder ->
                    binder.sync(SyncRequest.FORCE)
                    connection.unbind(context)
                },
            ).let { connection ->
                // A failed bind still holds the connection, and nothing syncs (R-34).
                if (!connection.bind(context)) {
                    runCatching { connection.unbind(context) }
                    log("Force sync: cannot bind SyncService", "SyncService", Log.WARN)
                }
            }
        }
    }

    @Inject
    lateinit var settingsRepository: SettingsRepository

    sealed class State(val name: String) {
        class Connecting(appName: String) : State(appName)

        class Syncing(
            val appName: String,
            val stage: RepositoryUpdater.Stage,
            val read: DataSize,
            val total: DataSize?,
        ) : State(appName)

        data object Finish : State("")

        /** 0-100, or null while it is unknown: connecting, or a download without a size. */
        val percent: Int?
            get() = when (this) {
                is Connecting, Finish -> null
                is Syncing -> when (stage) {
                    RepositoryUpdater.Stage.DOWNLOAD ->
                        (read percentBy total).takeIf { it >= 0 }?.let { (it * 0.4F).roundToInt() }

                    RepositoryUpdater.Stage.PROCESS -> 50
                    RepositoryUpdater.Stage.MERGE -> 75
                    RepositoryUpdater.Stage.COMMIT -> 90
                }
            }
    }

    private class Task(val repositoryId: Long, val manual: Boolean)
    private data class CurrentTask(
        val task: Task?,
        val job: CoroutinesJob,
        val hasUpdates: Boolean,
        val lastState: State,
    )

    private enum class Started { NO, AUTO, MANUAL }

    // started, tasks and currentTask are confined to the main thread: the binder methods and the
    // service callbacks run there, and the sync jobs switch to it before touching the queue.

    private var started = Started.NO
        set(value) {
            field = value
            syncing.value = value != Started.NO
        }
    private var foregroundFailed = false
    private val tasks = mutableListOf<Task>()
    private var currentTask: CurrentTask? = null

    private var updateNotificationBlockerFragment: WeakReference<Fragment>? = null

    private val downloadConnection = Connection(DownloadService::class.java)

    enum class SyncRequest { AUTO, MANUAL, FORCE }

    inner class Binder : android.os.Binder() {

        val state: SharedFlow<State>
            get() = syncState.asSharedFlow()

        private fun sync(ids: List<Long>, request: SyncRequest) {
            val cancelledTask =
                cancelCurrentTask { request == SyncRequest.FORCE && it.task?.repositoryId in ids }
            cancelTasks { !it.manual && it.repositoryId in ids }
            val currentIds = tasks.asSequence().map { it.repositoryId }.toSet()
            val manual = request != SyncRequest.AUTO
            tasks += ids.asSequence().filter {
                it !in currentIds &&
                    it != currentTask?.task?.repositoryId
            }.map { Task(it, manual) }
            handleNextTask(cancelledTask?.hasUpdates == true)
            if (request != SyncRequest.AUTO && started == Started.AUTO) {
                started = Started.MANUAL
                startServiceCompat()
                handleSetStarted()
                currentTask?.lastState?.let { publishForegroundState(true, it) }
            }
        }

        fun sync(request: SyncRequest) {
            lifecycleScope.launch {
                val settings = settingsRepository.getInitial()
                if (settings.rbLogsEnabled) RBLogWorker.fetchRBLogs(applicationContext)
                if (settings.dlStatsEnabled) {
                    DownloadStatsWorker.fetchDownloadStats(applicationContext)
                }
                // Read the repository list off the main thread: it is a blocking database
                // query that would otherwise delay the first frame of the sync request.
                val ids = withContext(Dispatchers.IO) {
                    Database.RepositoryAdapter.getAll()
                        .filter { it.enabled }
                        .map { it.id }
                }
                sync(ids, request)
            }
        }

        fun sync(repository: Repository) {
            if (repository.enabled) {
                sync(listOf(repository.id), SyncRequest.FORCE)
            }
        }

        suspend fun updateAllApps() = withContext(Dispatchers.IO) {
            val updates = Database.ProductAdapter.getUpdates(skipSignatureCheck = false)
            updateAllAppsInternal(updates)
        }

        /** Updates one app of the Updates list, as Update all does for every app. */
        suspend fun updateApp(packageName: String) = withContext(Dispatchers.IO) {
            val update = Database.ProductAdapter.getUpdates(skipSignatureCheck = false)
                .filter { it.packageName == packageName }
            updateAllAppsInternal(update)
        }

        fun setUpdateNotificationBlocker(fragment: Fragment?) {
            updateNotificationBlockerFragment = fragment?.let(::WeakReference)
            if (fragment != null) {
                notificationManager?.cancel(Constants.NOTIFICATION_ID_UPDATES)
            }
        }

        fun setEnabled(repository: Repository, enabled: Boolean): Boolean {
            Database.RepositoryAdapter.put(repository.enable(enabled))
            if (enabled) {
                val isRepoInTasks = repository.id != currentTask?.task?.repositoryId &&
                    !tasks.any { it.repositoryId == repository.id }
                if (isRepoInTasks) {
                    tasks += Task(repository.id, true)
                    handleNextTask(false)
                }
            } else {
                cancelTasks { it.repositoryId == repository.id }
                val cancelledTask = cancelCurrentTask {
                    it.task?.repositoryId == repository.id
                }
                handleNextTask(cancelledTask?.hasUpdates == true)
            }
            return true
        }

        fun isCurrentlySyncing(repositoryId: Long): Boolean {
            return currentTask?.task?.repositoryId == repositoryId
        }

        fun deleteRepository(repositoryId: Long): Boolean {
            val repository = Database.RepositoryAdapter.get(repositoryId)
            return repository != null && run {
                setEnabled(repository, false)
                Database.RepositoryAdapter.markAsDeleted(repository.id)
                true
            }
        }

        fun cancelAuto(): Boolean {
            val removed = cancelTasks { !it.manual }
            val currentTask = cancelCurrentTask { it.task?.manual == false }
            handleNextTask(currentTask?.hasUpdates == true)
            return removed || currentTask != null
        }
    }

    private val binder = Binder()
    override fun onBind(intent: Intent): Binder = binder

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()

        createNotificationChannel(
            id = Constants.NOTIFICATION_CHANNEL_SYNCING,
            name = getString(stringRes.syncing),
        )
        createNotificationChannel(
            id = Constants.NOTIFICATION_CHANNEL_UPDATES,
            name = getString(stringRes.updates),
        )

        lifecycleScope.launch {
            syncState
                .filter { currentTask != null }
                .sample(NOTIFICATION_UPDATE_SAMPLING.milliseconds)
                .collectLatest {
                    publishForegroundState(false, it)
                }
        }
        downloadConnection.bind(this)
    }

    override fun onTimeout(startId: Int) {
        super.onTimeout(startId)
        cancelTasks { true }
        cancelCurrentTask { true }
        stopSelf()
    }

    override fun onDestroy() {
        started = Started.NO
        super.onDestroy()
        downloadConnection.unbind(this)
        cancelTasks { true }
        cancelCurrentTask { true }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            tasks.clear()
            val cancelledTask = cancelCurrentTask { it.task != null }
            handleNextTask(cancelledTask?.hasUpdates == true)
            stopSelf()
        } else {
            val promoted = startForegroundSafe(
                id = Constants.NOTIFICATION_ID_SYNCING,
                notification = stateNotificationBuilder
                    .setContentTitle(getString(stringRes.syncing_FORMAT, ""))
                    .setContentText(getString(stringRes.connecting))
                    .setProgress(0, 0, true)
                    .build(),
            )
            if (!promoted) {
                handleForegroundDenied()
                return START_NOT_STICKY
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun cancelTasks(condition: (Task) -> Boolean): Boolean {
        return tasks.removeAll(condition)
    }

    private fun cancelCurrentTask(condition: ((CurrentTask) -> Boolean)): CurrentTask? {
        return currentTask?.let {
            if (condition(it)) {
                // Do not wait for the cancelled job here: this runs on the main thread and the job
                // can hold the updater lock for many seconds. The job stops at its next
                // cancellation check, rolls back its temporary tables, and never commits a
                // repository that was disabled or deleted meanwhile. Its completion does not
                // touch the next task because currentTask no longer points to it.
                currentTask = null
                it.job.cancel()
                it
            } else {
                null
            }
        }
    }

    private fun showNotificationError(repository: Repository, exception: Exception) {
        val errorTypeDesc = when (exception) {
            is RepositoryUpdater.UpdateException -> when (exception.errorType) {
                RepositoryUpdater.ErrorType.NETWORK -> getString(stringRes.network_error_DESC)
                RepositoryUpdater.ErrorType.HTTP -> getString(
                    stringRes.http_error_DESC,
                    exception.message.orEmpty(),
                )

                RepositoryUpdater.ErrorType.VALIDATION -> getString(stringRes.validation_index_error_DESC)
                RepositoryUpdater.ErrorType.PARSING -> getString(stringRes.parsing_index_error_DESC)
            }

            else -> getString(stringRes.unknown_error_DESC)
        }

        val description = buildString {
            append(errorTypeDesc)
            if (!exception.message.isNullOrBlank()) {
                append(": ")
                append(exception.message)
            }
        }

        val fullErrorDetails = buildString {
            appendLine("Repository: ${repository.name}")
            appendLine("Address: ${repository.address}")
            appendLine("Error Type: $errorTypeDesc")
            appendLine("Message: ${exception.message ?: "N/A"}")
            appendLine()
            appendLine("Stack Trace:")
            appendLine(exception.stackTraceToString())
            exception.cause?.let { cause ->
                appendLine()
                appendLine("Caused by: ${cause.javaClass.name}: ${cause.message}")
                appendLine(cause.stackTraceToString())
            }
        }

        val notificationTag = "repository-${repository.id}"
        val copyIntent = Intent(this, CopyErrorReceiver::class.java).apply {
            action = CopyErrorReceiver.ACTION_COPY_ERROR
            putExtra(CopyErrorReceiver.EXTRA_ERROR_DETAILS, fullErrorDetails)
            putExtra(CopyErrorReceiver.EXTRA_NOTIFICATION_TAG, notificationTag)
            putExtra(CopyErrorReceiver.EXTRA_NOTIFICATION_ID, Constants.NOTIFICATION_ID_SYNCING)
        }

        val copyPendingIntent = PendingIntent.getBroadcast(
            this,
            repository.id.toInt(),
            copyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        notificationManager?.notify(
            notificationTag,
            Constants.NOTIFICATION_ID_SYNCING,
            NotificationCompat
                .Builder(this, Constants.NOTIFICATION_CHANNEL_SYNCING)
                .setSmallIcon(AndroidR.drawable.stat_sys_warning)
                .setColor(
                    ContextThemeWrapper(this, styleRes.Theme_Main_Light)
                        .getColorFromAttr(AndroidR.attr.colorPrimary).defaultColor,
                )
                .setContentTitle(getString(stringRes.could_not_sync_FORMAT, repository.name))
                .setContentText(description)
                .setStyle(NotificationCompat.BigTextStyle().bigText(description))
                .addAction(
                    0,
                    getString(stringRes.copy_error_details),
                    copyPendingIntent,
                )
                .setAutoCancel(true)
                .build(),
        )
    }

    private val stateNotificationBuilder by lazy {
        NotificationCompat
            .Builder(this, Constants.NOTIFICATION_CHANNEL_SYNCING)
            .setSmallIcon(R.drawable.ic_sync)
            .setColor(
                ContextThemeWrapper(this, styleRes.Theme_Main_Light)
                    .getColorFromAttr(AndroidR.attr.colorPrimary).defaultColor,
            )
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

    private fun publishForegroundState(force: Boolean, state: State) {
        if (foregroundFailed) return
        if (!force && currentTask?.lastState == state) return
        currentTask = currentTask?.copy(lastState = state)
        if (started != Started.MANUAL) return
        val promoted = startForegroundSafe(
            id = Constants.NOTIFICATION_ID_SYNCING,
            notification = stateNotificationBuilder.apply {
                setContentTitle(getString(stringRes.syncing_FORMAT, state.name))
                when (state) {
                    is State.Connecting -> {
                        setContentText(getString(stringRes.connecting))
                        setProgress(0, 0, true)
                    }

                    is State.Syncing -> {
                        when (state.stage) {
                            RepositoryUpdater.Stage.DOWNLOAD -> {
                                if (state.total != null) {
                                    setContentText("${state.read} / ${state.total}")
                                    setProgress(
                                        MAX_PROGRESS,
                                        state.read percentBy state.total,
                                        false,
                                    )
                                } else {
                                    setContentText(state.read.toString())
                                    setProgress(0, 0, true)
                                }
                            }

                            RepositoryUpdater.Stage.PROCESS -> {
                                val progress = (state.read percentBy state.total)
                                    .takeIf { it != -1 }
                                setContentText(
                                    getString(
                                        stringRes.processing_FORMAT,
                                        "${progress ?: 0}%",
                                    ),
                                )
                                setProgress(MAX_PROGRESS, progress ?: 0, progress == null)
                            }

                            RepositoryUpdater.Stage.MERGE -> {
                                val progress = (state.read percentBy state.total)
                                setContentText(
                                    getString(
                                        stringRes.merging_FORMAT,
                                        "${state.read.value} / ${state.total?.value ?: state.read.value}",
                                    ),
                                )
                                setProgress(MAX_PROGRESS, progress, false)
                            }

                            RepositoryUpdater.Stage.COMMIT -> {
                                setContentText(getString(stringRes.saving_details))
                                setProgress(0, 0, true)
                            }
                        }
                    }

                    is State.Finish -> {}
                }
            }.build(),
        )
        if (!promoted) handleForegroundDenied()
    }

    private fun handleForegroundDenied() {
        if (foregroundFailed) return
        foregroundFailed = true
        cancelTasks { true }
        cancelCurrentTask { true }
        started = Started.NO
        stopForegroundCompat()
    }

    private fun handleSetStarted() {
        stateNotificationBuilder.setWhen(System.currentTimeMillis())
    }

    private fun handleNextTask(isIndexModified: Boolean) {
        if (currentTask != null) return
        // Skips tasks whose repository was deleted or disabled after it was queued.
        val next = takeNextRunnableTask(tasks) { Database.RepositoryAdapter.get(it.repositoryId) }
        if (next == null) {
            SyncMetrics.queueFinished()
            if (started != Started.NO) {
                lifecycleScope.launch {
                    handleUpdates()
                }
            }
            return
        }
        val (task, repository) = next
        val lastStarted = started
        val newStarted = if (task.manual || lastStarted == Started.MANUAL) {
            Started.MANUAL
        } else {
            Started.AUTO
        }
        started = newStarted
        if (newStarted == Started.MANUAL && lastStarted != Started.MANUAL) {
            startServiceCompat()
            handleSetStarted()
        }
        val initialState = State.Connecting(repository.name)
        SyncMetrics.queueTaskStarted()
        publishForegroundState(true, initialState)
        // Register the task before its job can run, so the job's completion always finds it.
        val downloadJob = lifecycleScope.downloadFile(
            task = task,
            repository = repository,
            isIndexModified = isIndexModified,
        )
        currentTask = CurrentTask(task, downloadJob, isIndexModified, initialState)
        downloadJob.start()
    }

    private fun CoroutineScope.downloadFile(
        task: Task,
        repository: Repository,
        isIndexModified: Boolean,
    ): CoroutinesJob = launch(Dispatchers.IO, start = CoroutineStart.LAZY) {
        val thisJob = coroutineContext[CoroutinesJob]
        var isNewlyModified = isIndexModified
        try {
            // Read here, off the main thread, so the binder never blocks on DataStore (R-30).
            val settings = settingsRepository.getInitial()
            val throttle = ProgressThrottle<RepositoryUpdater.Stage>(PROGRESS_INTERVAL)
            val response = RepositoryUpdater.update(
                this@SyncService,
                repository,
                settings.unstableUpdate,
            ) { stage, progress, total ->
                if (!throttle.shouldEmit(stage, SystemClock.elapsedRealtime())) return@update
                launch {
                    syncState.emit(
                        State.Syncing(
                            appName = repository.name,
                            stage = stage,
                            read = DataSize(progress),
                            total = total?.let { DataSize(it) },
                        ),
                    )
                }
            }
            isNewlyModified = when (response) {
                is Result.Error -> {
                    response.exception?.let {
                        it.printStackTrace()
                        if (task.manual) showNotificationError(repository, it as Exception)
                    }
                    response.data == true || isIndexModified
                }

                is Result.Success -> response.data || isIndexModified
            }
        } finally {
            withContext(NonCancellable + Dispatchers.Main.immediate) {
                // A cancelled job is no longer the current task: whoever cancelled it has
                // already moved the queue on.
                if (currentTask?.job === thisJob) {
                    currentTask = null
                    handleNextTask(isNewlyModified)
                }
            }
        }
    }

    private suspend fun handleUpdates() {
        try {
            // Leave the started state before suspending, so a sync requested meanwhile starts anew.
            val needStop = started == Started.MANUAL
            started = Started.NO
            if (needStop) stopForegroundCompat()

            val settings = settingsRepository.getInitial()
            val blocked = updateNotificationBlockerFragment?.get()?.isAdded == true
            val updates = Database.ProductAdapter.getUpdates(skipSignatureCheck = false)

            if (!blocked && updates.isNotEmpty()) {
                // SharedPreferences reads, notification building and Shizuku IPC checks are
                // blocking: run them on IO. State mutations return to the main thread.
                withContext(Dispatchers.IO) {
                    if (settings.notifyUpdate) {
                        notificationManager?.notify(
                            Constants.NOTIFICATION_ID_UPDATES,
                            updatesAvailableNotification(this@SyncService, updates),
                        )
                    }
                    // Apps excluded from automatic updates are notified above, not updated.
                    val automatic = updates.filterNot {
                        ProductPreferences[it.packageName].excludeFromAutoUpdate
                    }
                    if (settings.autoUpdate && automatic.isNotEmpty()) {
                        // Automatic updates cannot ask for the Shizuku permission: skip them and
                        // explain why, instead of letting every install fail without a message.
                        val shizukuAlive = isShizukuAlive()
                        if (shizukuBlocksAutoUpdate(
                                settings.installerType,
                                shizukuAlive,
                                shizukuAlive && isShizukuGranted(),
                                isSuiAvailable(),
                            )
                        ) {
                            notificationManager?.notify(
                                Constants.NOTIFICATION_ID_UPDATES,
                                shizukuAutoUpdateBlockedNotification(this@SyncService),
                            )
                        } else {
                            withContext(Dispatchers.Main.immediate) {
                                autoUpdating = true
                                autoUpdateStartedFor = automatic.map { it.packageName }
                            }
                            updateAllAppsInternal(automatic)
                        }
                    }
                }
            }

            syncState.emit(State.Finish)
        } finally {
            withContext(NonCancellable + Dispatchers.Main.immediate) {
                // Never clear currentTask here: a sync requested while the updates were being
                // handled may already be running. Only start tasks that nobody started yet.
                if (currentTask == null && tasks.isNotEmpty()) handleNextTask(false)
            }
        }
    }

    private suspend fun updateAllAppsInternal(
        updates: List<ProductItem>,
    ) = withContext(Dispatchers.IO) {
        updates
            // Update Droid-ify the last
            .sortedBy { if (it.packageName == packageName) 1 else -1 }
            .map {
                Database.InstalledAdapter.get(it.packageName, null) to
                    Database.RepositoryAdapter.get(it.repositoryId)
            }
            .filter { it.first != null && it.second != null }
            .forEach { (installItem, repo) ->
                val productRepo = Database.ProductAdapter.get(installItem!!.packageName, null)
                    .filter { it.repositoryId == repo!!.id }
                    .map { it to repo!! }
                downloadConnection.startUpdate(
                    installItem.packageName,
                    installItem,
                    productRepo,
                )
            }
    }

    @SuppressLint("SpecifyJobSchedulerIdRange")
    class Job : JobService() {
        // Main thread: the binder must be called there, and the collector below starts at once.
        private val jobScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private var syncParams: JobParameters? = null

        private fun finishJob(connection: Connection<SyncService.Binder, SyncService>) {
            val params = syncParams ?: return
            syncParams = null
            connection.unbind(this)
            jobFinished(params, false)
        }

        private val syncConnection =
            Connection(
                SyncService::class.java,
                onBind = { connection, binder ->
                    jobScope.launch {
                        // Start the sync only once the collector is subscribed, so that a fast
                        // sync cannot emit Finish before anyone listens (R-31).
                        binder.state.awaitFirstAfter(
                            start = {
                                binder.sync(SyncRequest.AUTO)
                                // Nothing to sync (no enabled repository): no Finish will come.
                                if (!isSyncing.value) finishJob(connection)
                            },
                            predicate = { it is State.Finish },
                        )
                        finishJob(connection)
                    }
                },
                onUnbind = { _, binder ->
                    binder.cancelAuto()
                    jobScope.coroutineContext.cancelChildren()
                    val params = syncParams
                    if (params != null) {
                        syncParams = null
                        jobFinished(params, true)
                    }
                },
            )

        override fun onStartJob(params: JobParameters): Boolean {
            syncParams = params
            syncConnection.bind(this)
            return true
        }

        override fun onStopJob(params: JobParameters): Boolean {
            syncParams = null
            jobScope.coroutineContext.cancelChildren()
            val reschedule = syncConnection.binder?.cancelAuto() == true
            syncConnection.unbind(this)
            return reschedule
        }

        companion object {
            fun schedule(context: Context, force: Boolean, autoSync: AutoSync) {
                val jobScheduler = context.jobScheduler
                if (autoSync == AutoSync.NEVER) {
                    jobScheduler?.cancel(Constants.JOB_ID_SYNC)
                    return
                }
                val syncConditions = when (autoSync) {
                    AutoSync.ALWAYS -> SyncPreference(NetworkType.CONNECTED)
                    AutoSync.WIFI_ONLY -> SyncPreference(NetworkType.UNMETERED)
                    AutoSync.WIFI_PLUGGED_IN -> SyncPreference(
                        NetworkType.UNMETERED,
                        pluggedIn = true,
                    )
                }
                val isCompleted = jobScheduler?.allPendingJobs
                    ?.any { it.id == Constants.JOB_ID_SYNC } == false
                if (force || isCompleted) {
                    val period = 12.hours.inWholeMilliseconds
                    val builder = JobInfo.Builder(
                        Constants.JOB_ID_SYNC,
                        ComponentName(context, Job::class.java),
                    )

                    builder.setRequiredNetworkType(syncConditions.toJobNetworkType())
                    if (SdkCheck.isOreo) {
                        builder.setRequiresCharging(syncConditions.pluggedIn)
                        builder.setRequiresBatteryNotLow(syncConditions.batteryNotLow)
                        builder.setRequiresStorageNotLow(true)
                    }
                    if (SdkCheck.isNougat) {
                        builder.setPeriodic(period, JobInfo.getMinFlexMillis())
                    } else {
                        builder.setPeriodic(period)
                    }
                    jobScheduler?.schedule(builder.build())
                }
            }
        }
    }
}

/**
 * Removes tasks from the front of [tasks] until one has an enabled repository, and returns it
 * with that repository. Returns null, with [tasks] empty, when no task can run.
 */
internal fun <T> takeNextRunnableTask(
    tasks: MutableList<T>,
    repositoryOf: (T) -> Repository?,
): Pair<T, Repository>? {
    while (tasks.isNotEmpty()) {
        val task = tasks.removeAt(0)
        val repository = repositoryOf(task)
        if (repository != null && repository.enabled) return task to repository
    }
    return null
}

/**
 * Subscribes to this flow, then calls [start], and returns the first value matching [predicate].
 * Values emitted by [start] itself are not lost, unlike subscribing after calling it.
 */
internal suspend fun <T> SharedFlow<T>.awaitFirstAfter(
    start: () -> Unit,
    predicate: (T) -> Boolean,
): T = onSubscription { start() }.first(predicate)
