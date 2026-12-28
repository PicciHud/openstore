package com.looker.droidify.ui.selfUpdate

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.looker.droidify.BuildConfig
import com.looker.droidify.databinding.SelfUpdatePageBinding
import com.looker.droidify.datastore.SettingsRepository
import com.looker.droidify.model.SelfUpdateRelease
import com.looker.droidify.ui.ScreenFragment
import com.looker.droidify.ui.selfUpdate.SelfUpdateViewModel.State
import com.looker.droidify.utility.common.extension.contentUri
import com.looker.droidify.utility.common.extension.systemBarsMargin
import com.looker.droidify.utility.extension.mainActivity
import com.looker.droidify.utility.extension.resources.TypefaceExtra
import com.looker.droidify.widget.showProgress
import dagger.hilt.android.AndroidEntryPoint
import io.noties.markwon.Markwon
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import com.looker.droidify.R.string as stringRes

/** The page of a pending OpenStore update: versions, release notes and the download-verify-
 * install flow. Everything is read from the stored settings, so opening it never touches the
 * network; only the download button does. */
@AndroidEntryPoint
class SelfUpdateFragment : ScreenFragment() {

    companion object {
        fun newInstance() = SelfUpdateFragment()
        private const val TAG = "SelfUpdateFragment"
        private const val APK_MIME = "application/vnd.android.package-archive"
    }

    @Inject
    lateinit var settingsRepository: SettingsRepository

    private val viewModel: SelfUpdateViewModel by viewModels()

    private var _binding: SelfUpdatePageBinding? = null
    private val binding get() = _binding!!

    private var markwon: Markwon? = null

    private var pendingRelease: SelfUpdateRelease? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        super.onCreateView(inflater, container, savedInstanceState)
        _binding = SelfUpdatePageBinding.inflate(inflater, container, false)
        // One instance per view: it resolves theme attributes from the view context.
        markwon = Markwon.create(requireContext())
        mainActivity.onToolbarCreated(toolbar)
        toolbar.title = getString(stringRes.self_update_page_title)
        binding.root.systemBarsMargin(persistentPadding = 0)
        fragmentBinding.fragmentContent.addView(binding.root)
        binding.downloadButton.setOnClickListener { onDownloadClick() }
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                settingsRepository.data.collectLatest { settings ->
                    val pending = settings.selfUpdatePendingRelease
                    pendingRelease = pending
                    setupView(pending)
                    binding.downloadButton.isVisible = pending != null
                    if (pending == null) {
                        binding.downloadStatus.isVisible = false
                        binding.downloadProgress.isVisible = false
                    }
                }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collectLatest { renderState(it) }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.installEvents.collect { event ->
                    launchInstallerIfCurrent(event.file, event.versionCode)
                }
            }
        }
        return fragmentBinding.root
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
        markwon = null
        pendingRelease = null
    }

    private fun setupView(pending: SelfUpdateRelease?) {
        with(binding) {
            installedVersion.text.typeface = TypefaceExtra.medium(root.context)
            installedVersion.title.setText(stringRes.self_update_installed_version)
            installedVersion.text.text = BuildConfig.VERSION_NAME
            availableVersion.title.setText(stringRes.self_update_available_version)
            releaseNotes.title.setText(stringRes.self_update_release_notes)
            if (pending == null) {
                availableVersion.text.text = getString(stringRes.self_update_no_pending)
                releaseNotes.text.text = ""
            } else {
                availableVersion.text.typeface = TypefaceExtra.medium(root.context)
                availableVersion.text.text = pending.tagName.removePrefix("v")
                // Markwon renders the GitHub markdown and makes the links clickable
                // (CorePlugin sets a LinkMovementMethod when none is present).
                markwon?.setMarkdown(releaseNotes.text, pending.body.orEmpty())
            }
        }
    }

    private fun renderState(state: State) {
        with(binding) {
            when (state) {
                State.Idle -> {
                    downloadStatus.isVisible = false
                    downloadProgress.isVisible = false
                    downloadButton.isEnabled = true
                    downloadButton.setText(stringRes.self_update_download_install)
                }

                is State.Downloading -> {
                    downloadStatus.isVisible = true
                    downloadStatus.text = getString(stringRes.self_update_downloading)
                    downloadProgress.showProgress(state.percent)
                    downloadButton.isEnabled = false
                }

                State.Verifying -> {
                    downloadStatus.isVisible = true
                    downloadStatus.text = getString(stringRes.self_update_verifying)
                    downloadProgress.showProgress(null)
                    downloadButton.isEnabled = false
                }

                is State.Ready -> {
                    downloadStatus.isVisible = false
                    downloadProgress.isVisible = false
                    downloadButton.isEnabled = true
                    downloadButton.setText(stringRes.self_update_install)
                }

                is State.Error -> {
                    downloadStatus.isVisible = true
                    downloadStatus.text = getString(state.messageRes)
                    downloadProgress.isVisible = false
                    downloadButton.isEnabled = true
                    downloadButton.setText(stringRes.self_update_retry)
                }
            }
        }
    }

    private fun onDownloadClick() {
        when (val state = viewModel.state.value) {
            is State.Ready -> {
                val file = state.file
                viewLifecycleOwner.lifecycleScope.launch {
                    launchInstallerIfCurrent(file)
                }
            }
            else -> pendingRelease?.let { viewModel.download(it) }
        }
    }

    /** Re-reads the stored release immediately before every installer handoff. */
    private suspend fun launchInstallerIfCurrent(file: File, expectedVersionCode: Long? = null) {
        val pending = settingsRepository.getInitial().selfUpdatePendingRelease
        pendingRelease = pending
        if ((expectedVersionCode == null || pending?.versionCode == expectedVersionCode) &&
            viewModel.isCurrent(pending, file)
        ) {
            launchInstaller(file)
        }
    }

    /** Hands the verified APK to the system installer: the normal confirmation flow, never a
     * silent install. */
    private fun launchInstaller(file: File) {
        val intent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
            setDataAndType(file.contentUri(requireContext()), APK_MIME)
            flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
        }
        try {
            startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch the system installer", e)
            viewModel.installerFailed()
        }
    }
}
