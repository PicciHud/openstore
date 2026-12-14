package com.looker.droidify.ui.tabsFragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.looker.droidify.MainActivity
import com.looker.droidify.databinding.HomeMenuSheetBinding
import com.looker.droidify.utility.extension.mainActivity

/**
 * Menu of the home screen, opened by the gear in the toolbar: Favourites, Repositories and
 * Settings. A fragment, so it survives rotation; Back, a drag down or a tap outside close it.
 */
class HomeMenuSheet : BottomSheetDialogFragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val binding = HomeMenuSheetBinding.inflate(inflater, container, false)
        binding.favourites.setOnClickListener { open { navigateFavourites() } }
        binding.repositories.setOnClickListener { open { navigateRepositories() } }
        binding.settings.setOnClickListener { open { navigatePreferences() } }
        return binding.root
    }

    private inline fun open(navigate: MainActivity.() -> Unit) {
        val activity = mainActivity
        dismiss()
        activity.navigate()
    }

    companion object {
        const val TAG = "HomeMenuSheet"
    }
}
