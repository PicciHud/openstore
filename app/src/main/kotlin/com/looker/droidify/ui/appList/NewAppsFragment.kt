package com.looker.droidify.ui.appList

import android.graphics.Color
import android.os.Bundle
import android.os.Parcelable
import android.view.View
import androidx.core.view.isInvisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.looker.droidify.R
import com.looker.droidify.databinding.RecyclerViewWithFabBinding
import com.looker.droidify.ui.tabsFragment.ExploreFilterViewModel
import com.looker.droidify.ui.tabsFragment.TabsFragment
import com.looker.droidify.utility.common.extension.getColorFromAttr
import com.looker.droidify.utility.extension.mainActivity
import com.looker.droidify.utility.getParcelableCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

/**
 * The full list keeps the newest apps of the last thirty days. The query drops the duplicates,
 * orders the rows and only then applies the limit, so the first fifty are the ones kept.
 */
internal const val NEW_APPS_LIMIT = 50

/** A separate screen in the home content area. Explore keeps its pager and scroll position. */
@AndroidEntryPoint
class NewAppsFragment : Fragment(R.layout.recycler_view_with_fab) {
    private val viewModel: AppListViewModel by viewModels()
    private val filters: ExploreFilterViewModel by activityViewModels()
    private val oldestFirst = MutableStateFlow(false)
    private val search = MutableStateFlow("")
    private var binding: RecyclerViewWithFabBinding? = null
    private var listControls: ListFabController? = null
    private var beforeSearch: Parcelable? = null

    internal fun setSearchQuery(query: String) {
        if (search.value == query) return
        if (search.value.isEmpty() || query.isEmpty()) {
            binding?.recyclerView?.let { list ->
                list.stopScroll()
                if (query.isNotEmpty() && beforeSearch == null) {
                    beforeSearch = list.layoutManager?.onSaveInstanceState()
                }
                list.isInvisible = true
            }
        }
        search.value = query
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        beforeSearch = savedInstanceState?.getParcelableCompat(BEFORE_SEARCH)
        oldestFirst.value = savedInstanceState?.getBoolean(ORDER) == true
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(ORDER, oldestFirst.value)
        outState.putParcelable(BEFORE_SEARCH, beforeSearch)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // Explore is visible behind this list during predictive Back.
        val background = view.context.getColorFromAttr(android.R.attr.colorBackground).defaultColor
        val tabs = requireParentFragment() as TabsFragment
        val controls = RecyclerViewWithFabBinding.bind(view)
        binding = controls
        controls.pullToRefresh.isEnabled = false
        controls.searchFab.contentDescription = getString(R.string.search_new_apps)
        val rows = NewAppsAdapter(
            toggleOrder = { oldestFirst.value = !oldestFirst.value },
            open = { mainActivity.navigateProduct(it) },
        )
        rows.stateRestorationPolicy = RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY
        val manager = LinearLayoutManager(requireContext())
        controls.recyclerView.apply {
            layoutManager = manager
            adapter = rows
            itemAnimator = null
        }
        listControls = controls.bindListControls(
            enabled = true,
            onSearch = tabs::openSearch,
            onScroll = { down, top ->
                tabs.setNewAppsNavigationHidden(hidesNavigation(down, top, rows.hasApps))
            },
            hasApps = { rows.hasApps },
        )
        viewLifecycleOwner.lifecycleScope.launch {
            tabs.searchExpanded.collect { expanded ->
                view.setBackgroundColor(if (expanded) Color.TRANSPARENT else background)
                listControls?.setSearchExpanded(expanded)
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                val apps = viewModel.newApps(filters.filter, NEW_APPS_LIMIT, search)
                combine(apps, oldestFirst) { result, oldest ->
                    newAppsRows(result, oldest)
                }.flowOn(Dispatchers.Default).collect { items ->
                    // Keep the anchor across syncs, rotation and a trip to app details.
                    val before = rows.currentList.firstOrNull() as? NewAppsRow.Header
                    val after = items.first() as NewAppsRow.Header
                    rows.submitList(items) {
                        if (binding !== controls || search.value != after.selection.query) return@submitList
                        controls.recyclerView.isInvisible = false
                        val anchor = beforeSearch
                        if (after.selection.query.isEmpty() && anchor != null) {
                            manager.onRestoreInstanceState(anchor)
                            beforeSearch = null
                        } else if (before != null && before.selection != after.selection) {
                            controls.recyclerView.stopScroll()
                            manager.scrollToPositionWithOffset(0, 0)
                            tabs.setNewAppsNavigationHidden(false)
                        }
                        listControls?.refresh()
                    }
                }
            }
        }
    }

    internal fun setSearchFabVisible(visible: Boolean) {
        listControls?.setSearchVisible(visible)
    }

    internal fun scrollToTop() {
        listControls?.scrollListToTop()
    }

    override fun onDestroyView() {
        listControls?.close()
        listControls = null
        binding = null
        super.onDestroyView()
    }

    private companion object {
        const val BEFORE_SEARCH = "beforeSearch"
        const val ORDER = "newAppsOldestFirst"
    }
}
