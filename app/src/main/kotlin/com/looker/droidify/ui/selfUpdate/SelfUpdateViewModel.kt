package com.looker.droidify.ui.selfUpdate

import android.content.Context
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.looker.droidify.R
import com.looker.droidify.datastore.SettingsRepository
import com.looker.droidify.di.IoDispatcher
import com.looker.droidify.di.SelfUpdateNetwork
import com.looker.droidify.model.SelfUpdateRelease
import com.looker.droidify.network.DataSize
import com.looker.droidify.network.Downloader
import com.looker.droidify.network.NetworkResponse
import com.looker.droidify.network.percentBy
import com.looker.droidify.service.SelfUpdateApkVerifier
import com.looker.droidify.utility.common.cache.Cache
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject

/**
 * The download-verify-install flow of a pending OpenStore update. Every job and file belongs to
 * an APK asset and a unique generation: a pending-release change cancels the old job and
 * invalidates its events, even when the version code is reused.
 */
@HiltViewModel
class SelfUpdateViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    @SelfUpdateNetwork private val downloader: Downloader,
    private val verifier: SelfUpdateApkVerifier,
    private val settingsRepository: SettingsRepository,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {

    sealed interface State {
        data object Idle : State
        data class Downloading(val percent: Int?) : State
        data object Verifying : State
        data class Ready(val file: File) : State
        data class Error(@StringRes val messageRes: Int) : State
    }

    data class InstallEvent(val versionCode: Long, val file: File)

    private val _state = MutableStateFlow<State>(State.Idle)
    val state = _state.asStateFlow()

    /** One-shot events of a verified APK ready for the system installer. */
    private val _installEvents = MutableSharedFlow<InstallEvent>(extraBufferCapacity = 1)
    val installEvents = _installEvents.asSharedFlow()

    private var downloadJob: Job? = null
    private var activeVersionCode: Long? = null
    private var activeAsset: SelfUpdateRelease.Asset? = null
    private var activeGeneration: String? = null
    private var activeFile: File? = null

    init {
        // The ViewModel stays active while the fragment is paused or in the background.
        viewModelScope.launch {
            settingsRepository.data.collect { settings ->
                onPendingReleaseChanged(settings.selfUpdatePendingRelease)
            }
        }
    }

    fun download(release: SelfUpdateRelease) {
        val versionCode = release.versionCode
        if (versionCode == null) {
            _state.value = State.Error(R.string.self_update_error_version)
            return
        }
        val asset = release.apkAsset ?: return
        if (activeVersionCode == versionCode && activeAsset == asset &&
            activeGeneration != null &&
            (_state.value is State.Downloading || _state.value is State.Verifying)
        ) {
            return
        }
        cancelActiveDownload()
        val generation = UUID.randomUUID().toString()
        activeVersionCode = versionCode
        activeAsset = asset
        activeGeneration = generation
        downloadJob = viewModelScope.launch {
            var file: File? = null
            try {
                val newFile = Cache.getReleaseFile(
                    context,
                    updateApkName(versionCode, generation),
                )
                file = newFile
                activeFile = newFile
                _state.value = State.Downloading(null)
                newFile.delete()
                val response = withContext(ioDispatcher) {
                    downloader.downloadToFile(asset.downloadUrl, newFile) { received, total ->
                        onProgress(generation, received, total)
                    }
                }
                if (activeGeneration != generation) return@launch
                when (response) {
                    is NetworkResponse.Success ->
                        verify(newFile, release, versionCode, generation)
                    is NetworkResponse.Error ->
                        fail(newFile, R.string.self_update_error_download, generation)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val messageRes = if (_state.value is State.Verifying) {
                    R.string.self_update_error_verification
                } else {
                    R.string.self_update_error_download
                }
                val currentFile = file
                if (currentFile != null) {
                    fail(currentFile, messageRes, generation)
                } else if (activeGeneration == generation) {
                    _state.value = State.Error(messageRes)
                }
            } finally {
                if (activeGeneration != generation) {
                    file?.delete()
                    if (activeFile == file) activeFile = null
                }
            }
        }
    }

    private suspend fun onProgress(generation: String, received: DataSize, total: DataSize?) {
        withContext(Dispatchers.Main.immediate) {
            if (activeGeneration != generation) return@withContext
            // percentBy answers -1 when the total is unknown: indeterminate progress bar.
            val percent = received.percentBy(total).takeIf { it >= 0 }
            _state.value = State.Downloading(percent)
        }
    }

    private suspend fun verify(
        file: File,
        release: SelfUpdateRelease,
        versionCode: Long,
        generation: String,
    ) {
        if (activeGeneration != generation) {
            file.delete()
            return
        }
        _state.value = State.Verifying
        val result = withContext(ioDispatcher) { verifier.verify(file, release) }
        if (activeGeneration != generation) {
            file.delete()
            return
        }
        when (result) {
            SelfUpdateApkVerifier.Result.Valid -> {
                // The fragment may be paused and its settings collector stopped. Re-read the
                // stored release after the suspending verifier call, then re-check our identity.
                val pending = settingsRepository.getInitial().selfUpdatePendingRelease
                if (activeGeneration != generation) {
                    file.delete()
                    return
                }
                if (pending?.versionCode != versionCode ||
                    pending?.apkAsset != release.apkAsset
                ) {
                    cancelActiveDownload()
                    return
                }
                _state.value = State.Ready(file)
                _installEvents.tryEmit(InstallEvent(versionCode, file))
            }

            SelfUpdateApkVerifier.Result.Invalid.Hash ->
                fail(file, R.string.self_update_error_hash, generation)
            SelfUpdateApkVerifier.Result.Invalid.NotAnApk ->
                fail(file, R.string.self_update_error_not_apk, generation)
            SelfUpdateApkVerifier.Result.Invalid.PackageName ->
                fail(file, R.string.self_update_error_package, generation)
            SelfUpdateApkVerifier.Result.Invalid.VersionCode ->
                fail(file, R.string.self_update_error_version, generation)
            SelfUpdateApkVerifier.Result.Invalid.Signature ->
                fail(file, R.string.self_update_error_signature, generation)
        }
    }

    private fun fail(file: File, @StringRes messageRes: Int, generation: String) {
        file.delete()
        if (activeGeneration == generation) {
            _state.value = State.Error(messageRes)
        }
    }

    /** Cancels the active job when the pending release changes or disappears. */
    fun onPendingReleaseChanged(pending: SelfUpdateRelease?) {
        if (pending?.versionCode != activeVersionCode ||
            pending?.apkAsset != activeAsset
        ) {
            cancelActiveDownload()
        }
    }

    /** True when the ready file still belongs to the release shown by the fragment. */
    fun isCurrent(release: SelfUpdateRelease?, file: File): Boolean =
        activeGeneration != null &&
            release?.versionCode == activeVersionCode &&
            release?.apkAsset == activeAsset &&
            activeFile == file

    /** True when an install event has not been invalidated by a newer job or pending release. */
    fun isCurrent(event: InstallEvent): Boolean =
        activeVersionCode == event.versionCode && activeFile == event.file

    private fun cancelActiveDownload() {
        downloadJob?.cancel()
        downloadJob = null
        activeVersionCode = null
        activeAsset = null
        activeGeneration = null
        val file = activeFile
        activeFile = null
        file?.delete()
        _state.value = State.Idle
    }

    /** The system installer could not be opened; the current release stays selected for retry. */
    fun installerFailed() {
        _state.value = State.Error(R.string.self_update_error_installer)
    }

    override fun onCleared() {
        super.onCleared()
        // Invalidate the running generation first, so the download's finally deletes its
        // partial file; cancelActiveDownload also drops the tracked file.
        activeGeneration = null
        cancelActiveDownload()
    }

    companion object {
        private fun updateApkName(versionCode: Long, generation: String) =
            "openstore-update-$versionCode-$generation.apk"
    }
}
