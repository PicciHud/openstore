package com.looker.droidify.ui.appList

import android.database.Cursor
import android.os.Bundle
import android.os.Parcelable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.looker.droidify.R
import com.looker.droidify.content.ProductPreferences
import com.looker.droidify.database.CursorOwner
import com.looker.droidify.datastore.extension.sortOrderName
import com.looker.droidify.datastore.model.SortOrder
import com.looker.droidify.databinding.RecyclerViewWithFabBinding
import com.looker.droidify.model.ProductItem
import com.looker.droidify.service.Connection
import com.looker.droidify.service.DownloadService
import com.looker.droidify.ui.tabsFragment.ExploreFilterViewModel
import com.looker.droidify.ui.tabsFragment.TabsFragment
import com.looker.droidify.utility.common.extension.dp
import com.looker.droidify.utility.common.extension.performTickFeedback
import com.looker.droidify.utility.common.extension.systemBarsMargin
import com.looker.droidify.utility.extension.mainActivity
import com.looker.droidify.utility.getParcelableCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.launch
import com.looker.droidify.R.string as stringRes

/**
 * Whether the bottom bar leaves its space to the list: while scrolling down among the apps, never
 * at the top or in a list without apps.
 */
internal fun hidesNavigation(scrollingDown: Boolean, atTop: Boolean, hasApps: Boolean): Boolean =
    scrollingDown && !atTop && hasApps

/** Position 0 includes a partially visible header; only a later first row puts it offscreen. */
internal fun shouldDeferHeaderBindForRestore(hasSavedState: Boolean, firstVisiblePosition: Int): Boolean =
    hasSavedState && firstVisiblePosition > 0

@AndroidEntryPoint
class AppListFragment() : Fragment(), CursorOwner.Callback {
    companion object {
        private const val STATE_RAIL_PAGE = "railPage"
        private const val STATE_LAYOUT_MANAGER = "layoutManager"
        private const val STATE_LAYOUT_FIRST_VISIBLE = "layoutFirstVisiblePosition"

        private const val EXTRA_SOURCE = "source"
        private const val STATE_BEFORE_SEARCH = "beforeSearch"
        private const val STATE_BEFORE_SEARCH_FIRST_VISIBLE = "beforeSearchFirstVisiblePosition"
    }

    /** Each list has a fixed order: the most recently updated apps first in Explore, by name elsewhere. */
    enum class Source(
        val titleResId: Int,
        val updateAll: Boolean,
        val order: SortOrder,
    ) {
        AVAILABLE(stringRes.available, false, SortOrder.UPDATED),
        INSTALLED(stringRes.installed, false, SortOrder.NAME),
        UPDATES(stringRes.updates, true, SortOrder.NAME),
    }

    constructor(source: Source) : this() {
        arguments = Bundle().apply {
            putString(EXTRA_SOURCE, source.name)
        }
    }

    val source by lazy { Source.valueOf(requireArguments().getString(EXTRA_SOURCE)!!) }

    private val viewModel: AppListViewModel by viewModels()
    private val exploreFilter: ExploreFilterViewModel by activityViewModels()

    private var _binding: RecyclerViewWithFabBinding? = null
    private val binding get() = _binding!!
    private var listControls: ListFabController? = null

    private lateinit var recyclerView: RecyclerView
    private lateinit var appListAdapter: AppListAdapter
    private var updatesHeader: UpdatesHeaderAdapter? = null
    private var listHeader: ListHeaderAdapter? = null

    // Updates list only: download and install progress of each row.
    private val downloadConnection = Connection(
        serviceClass = DownloadService::class.java,
        onBind = { _, binder -> collectProgress(binder) },
    )
    private var progressJob: Job? = null
    private var layoutManagerState: Parcelable? = null
    private var layoutManagerFirstVisiblePosition: Int = 0

    private var searchQuery: String = ""
    private var beforeSearch: Parcelable? = null
    private var beforeSearchFirstVisiblePosition: Int = 0

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = RecyclerViewWithFabBinding.inflate(inflater, container, false)

        searchQuery = (requireParentFragment() as TabsFragment).catalogQuery
        beforeSearch = savedInstanceState?.getParcelableCompat(STATE_BEFORE_SEARCH)
        beforeSearchFirstVisiblePosition = savedInstanceState?.getInt(STATE_BEFORE_SEARCH_FIRST_VISIBLE, 0) ?: 0
        // A tab can be recreated after the search was closed on a different tab.
        if (searchQuery.isEmpty() && beforeSearch != null) {
            layoutManagerState = beforeSearch
            layoutManagerFirstVisiblePosition = beforeSearchFirstVisiblePosition
            beforeSearch = null
            beforeSearchFirstVisiblePosition = 0
        } else {
            layoutManagerState = savedInstanceState?.getParcelableCompat(STATE_LAYOUT_MANAGER)
            layoutManagerFirstVisiblePosition = savedInstanceState?.getInt(STATE_LAYOUT_FIRST_VISIBLE, 0) ?: 0
        }

        val viewModel = viewModel

        // Updates has neither the arrow nor the search button.
        val hasScrollToTop = source != Source.UPDATES
        recyclerView = binding.recyclerView.apply {
            layoutManager = if (source == Source.UPDATES) {
                UpdatesLayoutManager(context) { (parentFragment as? TabsFragment)?.bottomBarSpace ?: 0 }
            } else {
                LinearLayoutManager(context)
            }
            isInvisible = searchQuery.isNotEmpty()
            isMotionEventSplittingEnabled = false
            setHasFixedSize(true)
            recycledViewPool.setMaxRecycledViews(AppListAdapter.ViewType.PRODUCT.ordinal, 30)
            appListAdapter = AppListAdapter(
                source = source,
                onClick = mainActivity::navigateProduct,
                onUpdate = { (parentFragment as? TabsFragment)?.updateApp(it) },
                onCancel = { downloadConnection.binder?.cancel(it) },
                onCheckForUpdates = { (parentFragment as? TabsFragment)?.refreshRepositories() },
            )
            adapter = if (source == Source.UPDATES) {
                val header = UpdatesHeaderAdapter(::showSignerMismatches)
                header.searching = searchQuery.isNotEmpty()
                updatesHeader = header
                ConcatAdapter(header, appListAdapter)
            } else {
                val header = ListHeaderAdapter(
                    scope = viewLifecycleOwner.lifecycleScope,
                    lifecycle = viewLifecycleOwner.lifecycle,
                    open = { mainActivity.navigateProduct(it.item.packageName) },
                    seeAll = { (parentFragment as? TabsFragment)?.openNewApps() },
                    orderName = requireContext().sortOrderName(source.order),
                    onFilterClick = if (source == Source.AVAILABLE) {
                        { (parentFragment as? TabsFragment)?.openFilters() }
                    } else {
                        null
                    },
                )
                header.filterActive = exploreFilter.filter.value.isActive
                header.deferAppsUntilRestore = shouldDeferHeaderBindForRestore(
                    hasSavedState = layoutManagerState != null,
                    firstVisiblePosition = layoutManagerFirstVisiblePosition,
                )
                if (source == Source.AVAILABLE) {
                    // Seed the retained result before the first bind; the flow still refreshes it.
                    header.apps = viewModel.cachedNewApps(
                        filter = exploreFilter.filter.value,
                        query = "",
                        limit = RAIL_LIMIT,
                    )?.apps
                }
                header.page = savedInstanceState?.getInt(STATE_RAIL_PAGE) ?: 0
                header.searching = searchQuery.isNotEmpty()
                listHeader = header
                // Shared view types keep the recycled view pool setting above for the rows.
                val config = ConcatAdapter.Config.Builder().setIsolateViewTypes(false).build()
                ConcatAdapter(config, header, appListAdapter)
            }
        }
        listControls = binding.bindListControls(
            enabled = hasScrollToTop,
            onSearch = { (parentFragment as? TabsFragment)?.openSearch() },
            onScroll = ::updateNavigation,
            hasApps = { appListAdapter.hasApps },
        )
        with(binding.updateAll) {
            if (source.updateAll) {
                setOnClickListener {
                    it.performTickFeedback()
                    (parentFragment as? TabsFragment)?.updateAll()
                }
                viewLifecycleOwner.lifecycleScope.launch {
                    val tabs = requireParentFragment() as TabsFragment
                    combine(viewModel.showUpdateAllButton, tabs.searchExpanded) { available, expanded ->
                        available && !expanded
                    }.collect { isVisible = it }
                }
                systemBarsMargin(16.dp)
            }
        }
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val tabs = requireParentFragment() as TabsFragment
        if (source != Source.UPDATES) {
            viewLifecycleOwner.lifecycleScope.launch {
                tabs.searchExpanded.collect { listControls?.setSearchExpanded(it) }
            }
        }
        binding.pullToRefresh.isEnabled = source == Source.AVAILABLE
        if (source == Source.AVAILABLE) {
            val refresh = binding.pullToRefresh
            val indicator = binding.refreshIndicator
            refresh.setOnRefreshListener {
                refresh.isRefreshing = false
                tabs.refreshRepositories()
            }
            ViewCompat.addAccessibilityAction(recyclerView, getString(stringRes.sync_repositories)) { _, _ ->
                tabs.refreshRepositories()
            }
            viewLifecycleOwner.lifecycleScope.launch {
                viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    combine(tabs.refreshInProgress, tabs.searchExpanded) { syncing, searching ->
                        syncing to searching
                    }.collect { (inProgress, searching) ->
                        refresh.isEnabled = !inProgress && !searching
                        indicator.isVisible = inProgress && !searching
                    }
                }
            }
        }
        if (source == Source.UPDATES) downloadConnection.bind(requireContext())
        mainActivity.cursorOwner.attach(
            callback = this,
            request = currentRequest(),
        )
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.reposStream.collect { repos ->
                        appListAdapter.repositories = repos.associateBy { it.id }
                    }
                }
                if (source == Source.AVAILABLE) {
                    launch {
                        exploreFilter.filter.collect { listHeader?.filterActive = it.isActive }
                    }
                    launch {
                        viewModel.newApps(exploreFilter.filter, RAIL_LIMIT).collect { listHeader?.apps = it.apps }
                    }
                }
                if (source == Source.UPDATES) {
                    launch {
                        tabs.refreshInProgress.collect {
                            appListAdapter.syncing = it
                        }
                    }
                    launch {
                        viewModel.signerMismatches.collect { updatesHeader?.signerMismatches = it }
                    }
                }
                launch {
                    val requests = if (source == Source.AVAILABLE) {
                        combine(viewModel.state, exploreFilter.filter) { _, _ -> }
                    } else if (source == Source.UPDATES) {
                        combine(
                            viewModel.state,
                            viewModel.checkSilentUpdates,
                            ProductPreferences.exclusionRevision,
                        ) { _, _, _ -> }
                    } else {
                        viewModel.state
                    }
                    requests.collect {
                        mainActivity.cursorOwner.attach(
                            callback = this@AppListFragment,
                            request = currentRequest(),
                        )
                    }
                }
            }
        }
    }

    /** The apps whose update is hidden because the signer changed; one opens its page. */
    private fun showSignerMismatches(items: List<ProductItem>) {
        if (items.isEmpty()) return
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(
                resources.getQuantityString(R.plurals.signer_changed_title, items.size, items.size),
            )
            .setItems(items.map { it.name }.toTypedArray<CharSequence>()) { _, which ->
                mainActivity.navigateProduct(items[which].packageName)
            }
            .setNegativeButton(stringRes.cancel, null)
            .show()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val hasPendingLayoutState = layoutManagerState != null
        val managerState = layoutManagerState ?: recyclerView.layoutManager?.onSaveInstanceState()
        if (managerState != null) {
            outState.putParcelable(STATE_LAYOUT_MANAGER, managerState)
            outState.putInt(
                STATE_LAYOUT_FIRST_VISIBLE,
                if (hasPendingLayoutState) layoutManagerFirstVisiblePosition else currentFirstVisiblePosition(),
            )
        }
        listHeader?.let { outState.putInt(STATE_RAIL_PAGE, it.page) }
        outState.putParcelable(STATE_BEFORE_SEARCH, beforeSearch)
        outState.putInt(STATE_BEFORE_SEARCH_FIRST_VISIBLE, beforeSearchFirstVisiblePosition)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        listControls?.close()
        listControls = null
        if (source == Source.UPDATES) {
            progressJob?.cancel()
            progressJob = null
            downloadConnection.unbind(requireContext())
        }
        _binding = null
        updatesHeader = null
        listHeader = null
        mainActivity.cursorOwner.detach(this)
    }

    override fun onCursorData(request: CursorOwner.Request, cursor: Cursor?) {
        if (source == Source.UPDATES) {
            val updates = cursor as UpdatesCursor?
            appListAdapter.updateInfos = updates?.infos.orEmpty()
            updatesHeader?.summary = updates?.summary
        }
        appListAdapter.cursor = cursor
        if (source == Source.UPDATES) {
            appListAdapter.buildPackagePositions()
        }
        appListAdapter.upToDate = source == Source.UPDATES && searchQuery.isEmpty()
        appListAdapter.emptyText = when {
            cursor == null -> ""
            searchQuery.isNotEmpty() -> {
                getString(stringRes.no_matching_applications_found)
            }

            else -> when (source) {
                Source.AVAILABLE -> getString(stringRes.no_applications_available)
                Source.INSTALLED -> getString(stringRes.no_applications_installed)
                // The list shows its own empty state (upToDate).
                Source.UPDATES -> ""
            }
        }
        // A loader reset can deliver null while restoring the list after a theme change.
        // Keep the saved position until the rows are available.
        if (cursor == null) return
        recyclerView.isInvisible = false
        layoutManagerState?.let {
            layoutManagerState = null
            layoutManagerFirstVisiblePosition = 0
            recyclerView.layoutManager?.onRestoreInstanceState(it)
        }
        updateHeaderRestoreDeferral()
        // The last app can leave the list while the bar is hidden: bring the bar back.
        if (!appListAdapter.hasApps) {
            updateNavigation(scrollingDown = false, atTop = true)
        }
        listControls?.refresh()
    }

    private fun updateHeaderRestoreDeferral() {
        listHeader?.deferAppsUntilRestore = shouldDeferHeaderBindForRestore(
            hasSavedState = layoutManagerState != null,
            firstVisiblePosition = layoutManagerFirstVisiblePosition,
        )
    }

    private fun currentFirstVisiblePosition(): Int =
        (recyclerView.layoutManager as? LinearLayoutManager)?.findFirstVisibleItemPosition() ?: 0

    private fun updateNavigation(scrollingDown: Boolean, atTop: Boolean) {
        (parentFragment as? TabsFragment)?.setListNavigationHidden(
            source = source,
            hidden = hidesNavigation(scrollingDown, atTop, appListAdapter.hasApps) &&
                (recyclerView.layoutManager as? UpdatesLayoutManager)?.canHideBar() != false,
        )
    }

    @OptIn(FlowPreview::class)
    private fun collectProgress(binder: DownloadService.Binder) {
        val owner = viewLifecycleOwnerLiveData.value ?: return
        progressJob?.cancel()
        progressJob = owner.lifecycleScope.launch {
            // Download progress changes many times a second: four updates a second are enough.
            val downloads = binder.downloadState.sample(250)
            combine(downloads, viewModel.installStates) { download, installs ->
                updateProgress(download, installs)
            }
                .distinctUntilChanged()
                .collect { progress ->
                    appListAdapter.setProgress(progress)
                    updatesHeader?.activity = UpdatesActivity.of(progress)
                }
        }
    }

    internal fun setSearchFabVisible(visible: Boolean) {
        if (source == Source.UPDATES) return
        listControls?.setSearchVisible(visible)
    }

    internal fun scrollToTop() {
        listControls?.scrollListToTop()
    }

    fun setSearchQuery(newSearchQuery: String) {
        if (view != null && searchQuery != newSearchQuery) {
            if (searchQuery.isEmpty() || newSearchQuery.isEmpty()) {
                recyclerView.stopScroll()
                // Do not show the old catalog while the first search cursor is loading.
                recyclerView.isInvisible = true
                if (newSearchQuery.isEmpty()) {
                    layoutManagerState = beforeSearch
                    layoutManagerFirstVisiblePosition = beforeSearchFirstVisiblePosition
                    beforeSearch = null
                    beforeSearchFirstVisiblePosition = 0
                } else {
                    beforeSearchFirstVisiblePosition = if (layoutManagerState != null) {
                        layoutManagerFirstVisiblePosition
                    } else {
                        currentFirstVisiblePosition()
                    }
                    beforeSearch = layoutManagerState ?: recyclerView.layoutManager?.onSaveInstanceState()
                    layoutManagerState = null
                    layoutManagerFirstVisiblePosition = 0
                    recyclerView.scrollToPosition(0)
                }
            }
            searchQuery = newSearchQuery
            updateHeaderRestoreDeferral()
            listHeader?.searching = newSearchQuery.isNotEmpty()
            updatesHeader?.searching = newSearchQuery.isNotEmpty()
            mainActivity.cursorOwner.attach(
                callback = this,
                request = currentRequest(),
            )
        }
    }

    private fun currentRequest() =
        viewModel.state.value.toRequest(
            source, searchQuery, exploreFilter.filter.value,
            checkSilent = viewModel.checkSilentUpdates.value,
            exclusionRevision = ProductPreferences.exclusionRevision.value,
        )
}
