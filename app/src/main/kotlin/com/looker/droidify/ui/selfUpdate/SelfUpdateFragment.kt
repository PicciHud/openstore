package com.looker.droidify.ui.selfUpdate

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.widget.NestedScrollView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.looker.droidify.BuildConfig
import com.looker.droidify.databinding.SelfUpdatePageBinding
import com.looker.droidify.datastore.SettingsRepository
import com.looker.droidify.model.SelfUpdateRelease
import com.looker.droidify.ui.ScreenFragment
import com.looker.droidify.utility.common.extension.systemBarsPadding
import com.looker.droidify.utility.extension.mainActivity
import dagger.hilt.android.AndroidEntryPoint
import io.noties.markwon.Markwon
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.looker.droidify.R.string as stringRes

/** The page of a pending OpenStore update: versions and release notes, read from the stored
 * settings, so opening it never touches the network. */
@AndroidEntryPoint
class SelfUpdateFragment : ScreenFragment() {

    companion object {
        fun newInstance() = SelfUpdateFragment()
    }

    @Inject
    lateinit var settingsRepository: SettingsRepository

    private var _binding: SelfUpdatePageBinding? = null
    private val binding get() = _binding!!

    private var markwon: Markwon? = null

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
        val scroll = NestedScrollView(binding.root.context)
        scroll.addView(binding.root)
        scroll.systemBarsPadding()
        fragmentBinding.fragmentContent.addView(scroll)
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                settingsRepository.data.collectLatest { settings ->
                    setupView(settings.selfUpdatePendingRelease)
                }
            }
        }
        return fragmentBinding.root
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
        markwon = null
    }

    private fun setupView(pending: SelfUpdateRelease?) {
        with(binding) {
            installedVersion.title.setText(stringRes.self_update_installed_version)
            installedVersion.text.text = BuildConfig.VERSION_NAME
            availableVersion.title.setText(stringRes.self_update_available_version)
            releaseNotes.title.setText(stringRes.self_update_release_notes)
            if (pending == null) {
                availableVersion.text.text = getString(stringRes.self_update_no_pending)
                releaseNotes.text.text = ""
            } else {
                availableVersion.text.text = pending.tagName.removePrefix("v")
                // Markwon renders the GitHub markdown and makes the links clickable
                // (CorePlugin sets a LinkMovementMethod when none is present).
                markwon?.setMarkdown(releaseNotes.text, pending.body.orEmpty())
            }
        }
    }
}
