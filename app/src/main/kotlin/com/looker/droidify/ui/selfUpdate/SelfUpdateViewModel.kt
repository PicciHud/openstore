package com.looker.droidify.ui.selfUpdate

import android.content.Context
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.looker.droidify.R
import com.looker.droidify.model.SelfUpdateRelease
import com.looker.droidify.network.DataSize
import com.looker.droidify.network.Downloader
import com.looker.droidify.network.NetworkResponse
import com.looker.droidify.network.percentBy
import com.looker.droidify.service.SelfUpdateApkVerifier
import com.looker.droidify.utility.common.cache.Cache
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/**
 * The download-verify-install flow of a pending OpenStore update. The steps are atomic: the APK
 * is verified immediately before it is handed to the system installer, and a failed check deletes
 * the file instead of offering it.
 */
@HiltViewModel
class SelfUpdateViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val downloader: Downloader,
    private val verifier: SelfUpdateApkVerifier,
) : ViewModel() {

    sealed interface State {
        data object Idle : State
        data class Downloading(val percent: Int?) : State
        data object Verifying : State
        data class Ready(val file: File) : State
        data class Error(@StringRes val messageRes: Int) : State
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state = _state.asStateFlow()

    /** One-shot events of a verified APK ready for the system installer. */
    private val _installEvents = MutableSharedFlow<File>(extraBufferCapacity = 1)
    val installEvents = _installEvents.asSharedFlow()

    fun download(release: SelfUpdateRelease) {
        if (_state.value is State.Downloading || _state.value is State.Verifying) return
        val asset = release.apkAsset ?: return
        viewModelScope.launch {
            _state.value = State.Downloading(null)
            val file = Cache.getReleaseFile(context, UPDATE_APK_NAME)
            file.delete()
            val response = withContext(Dispatchers.IO) {
                downloader.downloadToFile(asset.downloadUrl, file) { received, total ->
                    onProgress(received, total)
                }
            }
            when (response) {
                is NetworkResponse.Success -> verify(file, release)
                is NetworkResponse.Error -> {
                    file.delete()
                    _state.value = State.Error(R.string.self_update_error_download)
                }
            }
        }
    }

    private fun onProgress(received: DataSize, total: DataSize?) {
        // percentBy answers -1 when the total is unknown: that maps to an indeterminate bar.
        val percent = received.percentBy(total).takeIf { it >= 0 }
        _state.value = State.Downloading(percent)
    }

    private suspend fun verify(file: File, release: SelfUpdateRelease) {
        _state.value = State.Verifying
        val result = withContext(Dispatchers.IO) { verifier.verify(file, release) }
        when (result) {
            SelfUpdateApkVerifier.Result.Valid -> {
                _state.value = State.Ready(file)
                _installEvents.tryEmit(file)
            }

            SelfUpdateApkVerifier.Result.Invalid.Hash -> fail(file, R.string.self_update_error_hash)
            SelfUpdateApkVerifier.Result.Invalid.NotAnApk ->
                fail(file, R.string.self_update_error_not_apk)
            SelfUpdateApkVerifier.Result.Invalid.PackageName ->
                fail(file, R.string.self_update_error_package)
            SelfUpdateApkVerifier.Result.Invalid.VersionCode ->
                fail(file, R.string.self_update_error_version)
            SelfUpdateApkVerifier.Result.Invalid.Signature ->
                fail(file, R.string.self_update_error_signature)
        }
    }

    private fun fail(file: File, @StringRes messageRes: Int) {
        file.delete()
        _state.value = State.Error(messageRes)
    }

    /** Back to idle, e.g. when the pending update disappears or after an error was shown. */
    fun reset() {
        if (_state.value is State.Ready || _state.value is State.Error) {
            _state.value = State.Idle
        }
    }

    /** The system installer could not be opened; the verified file stays available for retry. */
    fun installerFailed() {
        _state.value = State.Error(R.string.self_update_error_installer)
    }

    companion object {
        private const val UPDATE_APK_NAME = "openstore-update.apk"
    }
}
