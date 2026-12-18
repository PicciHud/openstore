package com.looker.droidify.ui.appList

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.looker.droidify.R
import com.looker.droidify.databinding.ProductItemBinding
import com.looker.droidify.ui.ScreenFragment
import com.looker.droidify.ui.tabsFragment.ExploreFilterViewModel
import com.looker.droidify.utility.common.extension.loadAppIcon
import com.looker.droidify.utility.common.extension.systemBarsPadding
import com.looker.droidify.utility.extension.mainActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class NewAppsFragment : ScreenFragment() {
    private val viewModel: AppListViewModel by viewModels()
    private val filters: ExploreFilterViewModel by activityViewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        mainActivity.onToolbarCreated(toolbar)
        toolbar.setTitle(R.string.new_applications)
        val rows = Rows { mainActivity.navigateProduct(it.item.packageName) }
        rows.stateRestorationPolicy = RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY
        fragmentBinding.fragmentContent.addView(RecyclerView(requireContext()).apply {
            id = android.R.id.list
            layoutManager = LinearLayoutManager(context)
            adapter = rows
            systemBarsPadding(fabPadding = 0)
        })
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.newApps(filters.filter).collect { rows.submitList(it) }
            }
        }
    }

    private class Row(val binding: ProductItemBinding) : RecyclerView.ViewHolder(binding.root)

    private class Rows(private val open: (NewApp) -> Unit) : ListAdapter<NewApp, Row>(Diff) {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Row(ProductItemBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: Row, position: Int) {
            val app = getItem(position)
            with(holder.binding) {
                name.text = app.item.name
                summary.text = app.item.summary
                status.text = app.repository.name
                icon.loadAppIcon(app.item, app.repository)
                root.setOnClickListener { open(app) }
            }
        }
    }

    private object Diff : DiffUtil.ItemCallback<NewApp>() {
        override fun areItemsTheSame(oldItem: NewApp, newItem: NewApp) =
            oldItem.item.packageName == newItem.item.packageName

        override fun areContentsTheSame(oldItem: NewApp, newItem: NewApp) = oldItem.sameRow(newItem)
    }
}
