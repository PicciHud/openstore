package com.looker.droidify.ui.favourites

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.looker.droidify.R
import com.looker.droidify.ui.ScreenFragment
import com.looker.droidify.utility.common.extension.systemBarsPadding
import com.looker.droidify.utility.extension.mainActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class FavouritesFragment : ScreenFragment() {

    private val viewModel: FavouritesViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        super.onCreateView(inflater, container, savedInstanceState)
        val favourites = FavouriteFragmentAdapter { mainActivity.navigateProduct(it) }
        val view = fragmentBinding.root.apply {
            val content = fragmentBinding.fragmentContent
            content.addView(
                RecyclerView(content.context).apply {
                    id = android.R.id.list
                    layoutManager = LinearLayoutManager(context)
                    isVerticalScrollBarEnabled = false
                    setHasFixedSize(true)
                    favourites.stateRestorationPolicy =
                        RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY
                    adapter = favourites
                    systemBarsPadding(fabPadding = 0)
                },
            )
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.favouriteApps.collect { favourites.submitList(it) }
            }
        }

        toolbar.title = getString(R.string.favourites)
        return view
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        mainActivity.onToolbarCreated(toolbar)
        if (toolbar.navigationIcon != null) showCircularBackButton()
    }
}
