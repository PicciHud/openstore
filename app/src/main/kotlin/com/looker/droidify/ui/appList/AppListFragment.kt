package com.looker.droidify.ui.appList

import android.content.pm.PackageManager
import android.database.Cursor
import android.os.Build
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
import com.looker.droidify.installer.installers.session.canUpdateWithoutUserAction
import com.looker.droidify.installer.installers.session.updateOwner
import com.looker.droidify.database.Database
import com.looker.droidify.datastore.extension.sortOrderName
import com.looker.droidify.datastore.model.SortOrder
import com.looker.droidify.databinding.RecyclerViewWithFabBinding
import com.looker.droidify.model.ProductItem
import com.looker.droidify.service.Connection
import com.looker.droidify.service.DownloadService
import com.looker.droidify.ui.tabsFragment.ExploreFilterViewModel
import com.looker.droidify.ui.tabsFragment.TabsFragment
import com.looker.droidify.utility.common.Scroller
import com.looker.droidify.utility.common.extension.dp
import com.looker.droidify.utility.common.extension.getPackageInfoCompat
import com.looker.droidify.utility.common.extension.performTickFeedback
import com.looker.droidify.utility.common.extension.systemBarsMargin
import com.looker.droidify.utility.common.extension.systemBarsPadding
import com.looker.droidify.utility.extension.mainActivity
import com.looker.droidify.utility.getParcelableCompat
import com.looker.droidify.widget.RecyclerFastScroller
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale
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

@AndroidEntryPoint
class AppListFragment() : Fragment(), CursorOwner.Callback {
    companion object {
        private const val STATE_RAIL_PAGE = "railPage"
        private const val STATE_LAYOUT_MANAGER = "layoutManager"

        private const val EXTRA_SOURCE = "source"
        private const val EXTRA_SEARCH_QUERY = "search_query"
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

    private lateinit var recyclerView: RecyclerView
    private lateinit var appListAdapter: AppListAdapter
    private var updatesHeader: UpdatesHeaderAdapter? = null
    private var listHeader: ListHeaderAdapter? = null

    /** Last cursor of the Updates list, to read its rows again when a setting changes. */
    private var updatesCursor: Cursor? = null

    // Updates list only: download and install progress of each row.
    private val downloadConnection = Connection(
        serviceClass = DownloadService::class.java,
        onBind = { _, binder -> collectProgress(binder) },
    )
    private var progressJob: Job? = null
    private var scroller: Scroller? = null
    private var shortAnimationDuration: Int = 0
    private var layoutManagerState: Parcelable? = null

    private var searchQuery: String = ""

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = RecyclerViewWithFabBinding.inflate(inflater, container, false)

        shortAnimationDuration = resources.getInteger(android.R.integer.config_shortAnimTime)

        searchQuery = savedInstanceState?.getString(EXTRA_SEARCH_QUERY).orEmpty()

        val viewModel = viewModel

        val scrollToTop = binding.scrollToTop
        // Updates has neither the arrow nor the search button.
        val hasScrollToTop = source != Source.UPDATES
        recyclerView = binding.recyclerView.apply {
            layoutManager = LinearLayoutManager(context)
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
                updatesHeader = header
                ConcatAdapter(header, appListAdapter)
            } else {
                val header = ListHeaderAdapter(
                    scope = viewLifecycleOwner.lifecycleScope,
                    open = { mainActivity.navigateProduct(it.item.packageName) },
                    seeAll = { mainActivity.navigateNewApps() },
                    orderName = requireContext().sortOrderName(source.order),
                    onFilterClick = if (source == Source.AVAILABLE) {
                        { (parentFragment as? TabsFragment)?.openFilters() }
                    } else {
                        null
                    },
                )
                header.filterActive = exploreFilter.filter.value.isActive
                header.page = savedInstanceState?.getInt(STATE_RAIL_PAGE) ?: 0
                header.searching = searchQuery.isNotEmpty()
                listHeader = header
                // Shared view types keep the recycled view pool setting above for the rows.
                val config = ConcatAdapter.Config.Builder().setIsolateViewTypes(false).build()
                ConcatAdapter(config, header, appListAdapter)
            }
            systemBarsPadding()
            addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                    val atTop = !recyclerView.canScrollVertically(-1)
                    scrollToTop.isInvisible = !hasScrollToTop || atTop
                    if (atTop || (dy != 0 && recyclerView.scrollState != RecyclerView.SCROLL_STATE_IDLE)) {
                        updateNavigation(scrollingDown = dy > 0, atTop = atTop)
                    }
                }
            })
            RecyclerFastScroller(this) { scrollingDown ->
                updateNavigation(scrollingDown = scrollingDown, atTop = false)
            }
        }
        if (hasScrollToTop) {
            scrollToTop.setOnClickListener {
                it.performTickFeedback()
                recyclerView.stopScroll()
                (recyclerView.layoutManager as LinearLayoutManager).scrollToPositionWithOffset(0, 0)
            }
        }
        with(binding.searchFab) {
            isVisible = source != Source.UPDATES
            if (isVisible) {
                setOnClickListener {
                    it.performTickFeedback()
                    (parentFragment as? TabsFragment)?.openSearch()
                }
                systemBarsMargin(16.dp)
            }
        }
        with(binding.updateAll) {
            if (source.updateAll) {
                setOnClickListener {
                    it.performTickFeedback()
                    (parentFragment as? TabsFragment)?.updateAll()
                }
                viewLifecycleOwner.lifecycleScope.launch {
                    viewModel.showUpdateAllButton.collect {
                        isVisible = it
                    }
                }
                systemBarsMargin(16.dp)
            }
        }
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.pullToRefresh.isEnabled = source == Source.AVAILABLE
        if (source == Source.AVAILABLE) {
            val refresh = binding.pullToRefresh
            val indicator = binding.refreshIndicator
            val tabs = requireParentFragment() as TabsFragment
            refresh.setOnRefreshListener {
                refresh.isRefreshing = false
                tabs.refreshRepositories()
            }
            ViewCompat.addAccessibilityAction(recyclerView, getString(stringRes.sync_repositories)) { _, _ ->
                tabs.refreshRepositories()
            }
            viewLifecycleOwner.lifecycleScope.launch {
                viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    tabs.refreshInProgress.collect { inProgress ->
                        refresh.isEnabled = !inProgress
                        indicator.isVisible = inProgress
                    }
                }
            }
        }
        if (source == Source.UPDATES) downloadConnection.bind(requireContext())
        layoutManagerState = savedInstanceState?.getParcelableCompat(STATE_LAYOUT_MANAGER)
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
                        viewModel.newApps(exploreFilter.filter, RAIL_LIMIT).collect { listHeader?.apps = it }
                    }
                }
                if (source == Source.UPDATES) {
                    launch {
                        (requireParentFragment() as TabsFragment).refreshInProgress.collect {
                            appListAdapter.syncing = it
                        }
                    }
                    launch {
                        viewModel.signerMismatches.collect { updatesHeader?.signerMismatches = it }
                    }
                    launch {
                        // The settings arrive after the first rows: read the rows again.
                        viewModel.checkSilentUpdates.collect {
                            val cursor = updatesCursor
                            if (cursor != null && !cursor.isClosed) {
                                appListAdapter.updateInfos = cursor.readUpdateInfos()
                            }
                        }
                    }
                }
                launch {
                    val requests = if (source == Source.AVAILABLE) {
                        combine(viewModel.state, exploreFilter.filter) { _, _ -> }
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
        val managerState = layoutManagerState ?: recyclerView.layoutManager?.onSaveInstanceState()
        if (managerState != null) {
            outState.putParcelable(STATE_LAYOUT_MANAGER, managerState)
        }
        listHeader?.let { outState.putInt(STATE_RAIL_PAGE, it.page) }
        outState.putString(EXTRA_SEARCH_QUERY, searchQuery)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        if (source == Source.UPDATES) {
            progressJob?.cancel()
            progressJob = null
            downloadConnection.unbind(requireContext())
        }
        _binding = null
        updatesHeader = null
        listHeader = null
        updatesCursor = null
        scroller = null
        mainActivity.cursorOwner.detach(this)
    }

    override fun onCursorData(request: CursorOwner.Request, cursor: Cursor?) {
        if (source == Source.UPDATES) {
            updatesCursor = cursor
            val infos = cursor?.readUpdateInfos().orEmpty()
            appListAdapter.updateInfos = infos
            updatesHeader?.summary = cursor?.let { infos.size to infos.values.sumOf { it.size } }
        }
        appListAdapter.cursor = cursor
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
        layoutManagerState?.let {
            layoutManagerState = null
            recyclerView.layoutManager?.onRestoreInstanceState(it)
        }
        // The last app can leave the list while the bar is hidden: bring the bar back.
        if (!appListAdapter.hasApps) {
            updateNavigation(scrollingDown = false, atTop = true)
        }
    }

    private fun updateNavigation(scrollingDown: Boolean, atTop: Boolean) {
        (parentFragment as? TabsFragment)?.setListNavigationHidden(
            source = source,
            hidden = hidesNavigation(scrollingDown, atTop, appListAdapter.hasApps),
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

    /** New version, size, changes and new permissions of every row of the Updates list. */
    private fun Cursor.readUpdateInfos(): Map<String, UpdateInfo> {
        val cursor = this
        val packageManager = requireContext().packageManager
        val checkSilent = viewModel.checkSilentUpdates.value
        val self = requireContext().packageName
        return buildMap {
            for (position in 0 until cursor.count) {
                cursor.moveToPosition(position)
                val product = Database.ProductAdapter.transformUpdateProduct(cursor) ?: continue
                val packageName = Database.ProductAdapter.transformPackageName(cursor)
                val info = product.toUpdateInfo()
                val manual = ProductPreferences[packageName].excludeFromAutoUpdate
                val needsConfirmation = checkSilent && !manual && !canUpdateWithoutUserAction(
                    sdk = Build.VERSION.SDK_INT,
                    updateTargetSdk = product.displayRelease?.targetSdkVersion ?: 0,
                    owner = packageManager.updateOwner(packageName),
                    self = self,
                )
                put(
                    packageName,
                    info.copy(
                        newPermissions = packageManager.newPermissionLabels(
                            packageName,
                            product.displayRelease?.permissions.orEmpty(),
                        ),
                        manual = manual,
                        needsConfirmation = needsConfirmation,
                    ),
                )
            }
        }
    }

    /**
     * Labels of the permissions that the release asks for and the installed version does not.
     * Permissions that this device does not define (of other apps) have no label and are left out,
     * as in the permissions of the app page.
     */
    private fun PackageManager.newPermissionLabels(
        packageName: String,
        release: List<String>,
    ): List<String> {
        if (release.isEmpty()) return emptyList()
        val info = getPackageInfoCompat(packageName, PackageManager.GET_PERMISSIONS)
            ?: return emptyList()
        // An installed version without permissions has none to compare: all are new.
        val installed = info.requestedPermissions.orEmpty().toSet()
        return newPermissions(release, installed).mapNotNull { permission ->
            try {
                getPermissionInfo(permission, 0).loadLabel(this).toString()
                    .replaceFirstChar { it.titlecase(Locale.getDefault()) }
            } catch (_: PackageManager.NameNotFoundException) {
                null
            }
        }
    }

    internal fun setSearchFabVisible(visible: Boolean) {
        if (source == Source.UPDATES) return
        val fab = _binding?.searchFab ?: return
        if (visible) fab.show() else fab.hide()
    }

    fun setSearchQuery(newSearchQuery: String) {
        if (view != null) {
            searchQuery = newSearchQuery
            if (source == Source.AVAILABLE) listHeader?.searching = newSearchQuery.isNotEmpty()
            mainActivity.cursorOwner.attach(
                callback = this,
                request = currentRequest(),
            )
        }
    }

    private fun currentRequest() =
        viewModel.state.value.toRequest(source, searchQuery, exploreFilter.filter.value)
}
