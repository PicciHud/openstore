package com.looker.droidify.ui.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.looker.droidify.compose.settings.SettingsScreen
import com.looker.droidify.compose.settings.SettingsViewModel
import com.looker.droidify.compose.theme.DroidifyTheme
import com.looker.droidify.datastore.model.Theme
import com.looker.droidify.utility.common.isIgnoreBatteryEnabled
import com.looker.droidify.utility.extension.mainActivity
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class SettingsFragment : Fragment() {

    companion object {
        fun newInstance() = SettingsFragment()
    }

    private val viewModel: SettingsViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        // Before the first frame, so the battery notice does not push the list down later.
        viewModel.updateBackgroundAccessState(requireContext().isIgnoreBatteryEnabled())
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                val isDarkTheme = when (settings.theme) {
                    Theme.DARK -> true
                    Theme.LIGHT -> false
                    Theme.SYSTEM -> isSystemInDarkTheme()
                }
                DroidifyTheme(
                    darkTheme = isDarkTheme,
                    dynamicColor = settings.dynamicTheme,
                ) {
                    SettingsScreen(
                        viewModel = viewModel,
                        onBackClick = { activity?.onBackPressedDispatcher?.onBackPressed() },
                        onSelfUpdateClick = { mainActivity.navigateSelfUpdate() },
                    )
                }
            }
        }
    }
}
