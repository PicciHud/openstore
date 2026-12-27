package com.looker.droidify.ui.tabsFragment

import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.TextView
import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.widget.SearchView
import androidx.appcompat.widget.Toolbar
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.children
import androidx.core.view.doOnLayout
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.commitNow
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.navigation.NavigationBarView
import com.google.android.material.navigationrail.NavigationRailView
import com.looker.droidify.R
import com.looker.droidify.database.Database
import com.looker.droidify.databinding.TabsContentBinding
import com.looker.droidify.databinding.TabsToolbarBinding
import com.looker.droidify.installer.installers.checkShizuku
import com.looker.droidify.installer.installers.launchShizuku
import com.looker.droidify.service.Connection
import com.looker.droidify.service.SyncService
import com.looker.droidify.ui.ScreenFragment
import com.looker.droidify.ui.appDetail.shizukuDialog
import com.looker.droidify.ui.appList.AppListFragment
import com.looker.droidify.ui.appList.NewAppsFragment
import com.looker.droidify.utility.common.Debouncer
import com.looker.droidify.utility.common.device.Huawei
import com.looker.droidify.utility.common.extension.homeAsUp
import com.looker.droidify.utility.common.extension.performTickFeedback
import com.looker.droidify.utility.common.sdkAbove
import com.looker.droidify.utility.extension.mainActivity
import com.looker.droidify.widget.FocusSearchView
import com.looker.droidify.widget.addThemeToggle
import com.looker.droidify.widget.showProgress
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import com.looker.droidify.R.string as stringRes

@AndroidEntryPoint
class TabsFragment : ScreenFragment() {

    enum class BackAction {
        CloseNewApps,
        ClearFilter,
        CollapseSearchView,
        None,
    }

    private val viewModel: TabsViewModel by viewModels()
    private val exploreFilter: ExploreFilterViewModel by activityViewModels()

    companion object {
        private const val NEW_APPS = "newApps"
        private const val STATE_NEW_SEARCH = "newAppsSearch"
        private const val STATE_PAGE = "homePage"
        private const val STATE_SEARCH_FOCUSED = "searchFocused"
        private const val STATE_SEARCH_QUERY = "searchQuery"
        private const val SEARCH_DEBOUNCE_MILLIS = 300L
    }

    private var searchMenuItem: MenuItem? = null
    private var menuSheetItem: MenuItem? = null
    private var themeMenuItem: MenuItem? = null
    private var filterMenuItem: MenuItem? = null
    private var newApps: NewAppsFragment? = null
    private var newAppsBack: NewAppsBackPreview? = null
    private var navigation: NavigationBarView? = null
    private var viewPager: ViewPager2? = null
    private var onBackPressedCallback: OnBackPressedCallback? = null

    private var searchQuery = ""
    private var pendingSearchQuery: String? = null
    private val searchDebouncer by lazy { Debouncer(lifecycleScope, SEARCH_DEBOUNCE_MILLIS) }

    internal val searchExpanded: StateFlow<Boolean>
        get() = viewModel.isSearchActionItemExpanded

    internal val refreshInProgress
        get() = combine(mainActivity.manualRefresh.pending, SyncService.isSyncing) { pending, syncing ->
            pending || syncing
        }

    private val syncConnection = Connection(
        serviceClass = SyncService::class.java,
        onBind = { _, _ ->
            viewPager?.let {
                val source = AppListFragment.Source.entries[it.currentItem]
                updateUpdateNotificationBlocker(source)
            }
        },
    )

    private var navigationHidden = false

    private var needSelectUpdates = false

    private var needSelectExplore = false

    private var shizukuCheck: Job? = null

    private val productFragments: Sequence<AppListFragment>
        get() = if (host == null) {
            emptySequence()
        } else {
            childFragmentManager.fragments.asSequence().mapNotNull { it as? AppListFragment }
        }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        syncConnection.bind(requireContext())

        mainActivity.onToolbarCreated(toolbar)
        newApps = childFragmentManager.findFragmentByTag(NEW_APPS) as? NewAppsFragment
        // Move focus from SearchView to Toolbar
        toolbar.isFocusable = true
        toolbar.addOnLayoutChangeListener { bar, _, _, _, _, _, _, _, _ ->
            alignNewAppsTitle(bar as Toolbar)
        }

        val searchView = FocusSearchView(toolbar.context).apply {
            maxWidth = Int.MAX_VALUE
            queryHint = getString(stringRes.search)
            setOnQueryTextListener(
                object : SearchView.OnQueryTextListener {
                    override fun onQueryTextSubmit(query: String?): Boolean {
                        clearFocus()
                        if (isResumed) searchDebouncer.now {
                            setSearchQuery(query)
                            // Only an explicit submit jumps: typing keeps the reader's position.
                            scrollActiveListToTop()
                        }
                        return true
                    }

                    override fun onQueryTextChange(newText: String?): Boolean {
                        if (isResumed) {
                            // One search per pause in typing; clearing the search is immediate.
                            if (newText.isNullOrEmpty()) {
                                searchDebouncer.now { setSearchQuery(newText) }
                            } else {
                                searchDebouncer.submit { if (isResumed) setSearchQuery(newText) }
                            }
                        }
                        return true
                    }
                },
            )
        }

        toolbar.menu.apply {
            if (!Huawei.isHuaweiEmui) {
                sdkAbove(Build.VERSION_CODES.P) {
                    setGroupDividerEnabled(true)
                }
            }

            searchMenuItem = add(0, R.id.toolbar_search, 0, stringRes.search)
                .setActionView(searchView)
                .setShowAsActionFlags(
                    MenuItem.SHOW_AS_ACTION_COLLAPSE_ACTION_VIEW,
                )
                .setOnActionExpandListener(
                    object : MenuItem.OnActionExpandListener {
                        override fun onMenuItemActionExpand(item: MenuItem): Boolean {
                            viewModel.isSearchActionItemExpanded.value = true
                            filterMenuItem?.isVisible = false
                            menuSheetItem?.isVisible = false
                            themeMenuItem?.isVisible = false
                            // Typing three letters starts the fuzzy search: have its index ready.
                            lifecycleScope.launch(Dispatchers.IO) {
                                Database.ProductAdapter.warmSearchIndex()
                            }
                            return true
                        }

                        override fun onMenuItemActionCollapse(item: MenuItem): Boolean {
                            viewModel.isSearchActionItemExpanded.value = false
                            menuSheetItem?.isVisible = newApps == null
                            filterMenuItem?.isVisible = newApps != null
                            if (newApps != null) searchDebouncer.now { newApps?.setSearchQuery("") }
                            themeMenuItem?.isVisible = true
                            return true
                        }
                    },
                )
                .apply { isVisible = false }

            // The gear opens the home menu (Favourites, Repositories, Settings) from the bottom.
            menuSheetItem = add(0, R.id.toolbar_menu, 1, stringRes.show_more)
                .setIcon(R.drawable.ic_settings)
                .setShowAsActionFlags(MenuItem.SHOW_AS_ACTION_ALWAYS)
                .setOnMenuItemClickListener {
                    if (childFragmentManager.findFragmentByTag(HomeMenuSheet.TAG) == null) {
                        toolbar.performTickFeedback()
                        HomeMenuSheet().show(childFragmentManager, HomeMenuSheet.TAG)
                    }
                    true
                }
        }

        filterMenuItem = toolbar.menu.add(0, R.id.toolbar_filter, 1, stringRes.filter_apps)
            .setActionView(R.layout.toolbar_filter_button)
            .setShowAsActionFlags(MenuItem.SHOW_AS_ACTION_ALWAYS)
        filterMenuItem?.actionView?.setOnClickListener {
            it.performTickFeedback()
            openFilters()
        }
        themeMenuItem = toolbar.addThemeToggle(viewModel::setTheme)
        searchQuery = savedInstanceState?.getString(STATE_SEARCH_QUERY).orEmpty()
        if (newApps == null) setSearchQuery(searchQuery)

        val syncState =
            TabsToolbarBinding.inflate(layoutInflater, fragmentBinding.toolbarExtra, true).syncState
        val home = TabsContentBinding.inflate(layoutInflater, fragmentBinding.fragmentContent, true)
        val content = home.pageContent
        // A bottom bar in portrait, a navigation rail in landscape (layout-land/tabs_content.xml).
        val navigation = home.root.findViewById<NavigationBarView>(R.id.bottom_navigation)
        val rail = navigation is NavigationRailView
        // The bottom bar needs a second frame for Material to size its indicator. Keep the
        // rail visible from the first frame so theme recreation never draws an empty strip.
        if (!rail) {
            navigation.alpha = 0f
            navigation.doOnLayout { bar -> bar.post { bar.alpha = 1f } }
        }
        this.navigation = navigation

        for (source in AppListFragment.Source.entries) {
            val icon = when (source) {
                AppListFragment.Source.AVAILABLE -> R.drawable.ic_nav_explore
                AppListFragment.Source.INSTALLED -> R.drawable.ic_nav_installed
                AppListFragment.Source.UPDATES -> R.drawable.ic_nav_updates
            }
            navigation.menu.add(0, source.titleResId, source.ordinal, source.titleResId).setIcon(icon)
        }
        navigation.setOnItemSelectedListener { item ->
            closeNewApps()
            // Called for taps only, also on the selected item, which gives no feedback.
            if (item.order != viewPager?.currentItem) navigation.performTickFeedback()
            viewPager?.currentItem = item.order
            true
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bottomInsetTypes = WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.ime()
            // The rail takes the side system bar inset, so the list does not add it again.
            fun startInset(insets: WindowInsetsCompat): Int =
                if (rail) insets.getInsets(WindowInsetsCompat.Type.systemBars()).left else 0
            ViewCompat.getRootWindowInsets(mainActivity.window.decorView)?.let { insets ->
                home.root.updatePadding(
                    left = startInset(insets),
                    bottom = insets.getInsets(bottomInsetTypes).bottom,
                )
            }
            ViewCompat.setOnApplyWindowInsetsListener(home.root) { root, insets ->
                val left = startInset(insets)
                val bottom = insets.getInsets(bottomInsetTypes).bottom
                root.updatePadding(left = left, bottom = bottom)
                insets.inset(left, 0, 0, bottom)
            }
        }

        viewPager = ViewPager2(content.context).apply {
            id = R.id.fragment_pager
            adapter = object : FragmentStateAdapter(this@TabsFragment) {
                override fun getItemCount(): Int = AppListFragment.Source.entries.size
                override fun createFragment(position: Int): Fragment = AppListFragment(
                    source = AppListFragment.Source.entries[position],
                ).also { it.setSearchQuery(searchQuery) }
            }
            content.addView(this)
            registerOnPageChangeCallback(pageChangeCallback)
            offscreenPageLimit = 1
        }
        newAppsBack = NewAppsBackPreview(
            pager = requireNotNull(viewPager),
            pageView = { newApps?.view },
            close = { closeNewApps(animateExit = true) },
        )
        updateHomeScreen()

        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.CREATED) {
                // Collected here too, not only by the sheet: a filter on a repository or category
                // that no longer exists is dropped while the sheet is closed.
                launch { exploreFilter.options.collect {} }
                launch {
                    viewModel.updatesCount.collect { count ->
                        navigation.getOrCreateBadge(AppListFragment.Source.UPDATES.titleResId).apply {
                            isVisible = count > 0
                            number = count
                        }
                    }
                }
                launch {
                    combine(
                        exploreFilter.filter,
                        viewModel.isSearchActionItemExpanded,
                    ) { filter, _ -> filter.isActive }.collect { active ->
                        updateFilterButton(active)
                        refreshBackCallback()
                    }
                }
                launch {
                    SyncService.syncState.collect {
                        if (it == SyncService.State.Finish) {
                            syncState.isVisible = false
                        } else {
                            syncState.showProgress(it.percent)
                        }
                    }
                }
            }
        }

        // The filter can be active already: it outlives this view.
        onBackPressedCallback = object : OnBackPressedCallback(
            enabled = !isHidden && !mainActivity.hasPageOnTop && backAction != BackAction.None,
        ) {
            override fun handleOnBackStarted(backEvent: BackEventCompat) {
                if (backAction == BackAction.CloseNewApps && !childFragmentManager.isStateSaved) {
                    newAppsBack?.start(backEvent.touchX)
                }
            }

            override fun handleOnBackProgressed(backEvent: BackEventCompat) {
                newAppsBack?.progressed(backEvent.progress)
            }

            override fun handleOnBackCancelled() {
                newAppsBack?.cancel()
            }

            override fun handleOnBackPressed() {
                if (backAction == BackAction.CloseNewApps && newAppsBack?.commit() == true) return
                newAppsBack?.reset()
                performOnBackPressed()
            }
        }
        onBackPressedCallback?.let {
            mainActivity.onBackPressedDispatcher.addCallback(
                viewLifecycleOwner,
                it,
            )
        }
    }

    override fun onResume() {
        super.onResume()

        val psq = pendingSearchQuery
        if (psq != null) {
            activateSearch(psq)
            pendingSearchQuery = null
        }
    }

    override fun onStop() {
        newAppsBack?.reset()
        super.onStop()
    }

    override fun onDestroyView() {
        newAppsBack?.reset()
        newAppsBack = null
        super.onDestroyView()

        searchMenuItem = null
        menuSheetItem = null
        themeMenuItem = null
        filterMenuItem = null
        newApps = null
        navigation?.animate()?.cancel()
        navigation = null
        navigationHidden = false
        viewPager?.unregisterOnPageChangeCallback(pageChangeCallback)
        viewPager = null

        syncConnection.unbind(requireContext())

        onBackPressedCallback = null
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        viewPager?.let { outState.putInt(STATE_PAGE, it.currentItem) }
        outState.putBoolean(STATE_SEARCH_FOCUSED, searchMenuItem?.actionView?.hasFocus() == true)
        outState.putString(STATE_SEARCH_QUERY, searchQuery)
        if (newApps != null && searchMenuItem?.isActionViewExpanded == true) {
            // The latest keystroke may still be waiting for the search debounce.
            val search = searchMenuItem?.actionView as FocusSearchView
            outState.putString(STATE_NEW_SEARCH, search.query.toString())
        }
    }

    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)

        val search = searchMenuItem?.actionView as FocusSearchView
        val localQuery = savedInstanceState?.getString(STATE_NEW_SEARCH)
        if (newApps != null && localQuery != null) {
            search.allowFocus = savedInstanceState.getBoolean(STATE_SEARCH_FOCUSED)
            openSearch()
            search.setQuery(localQuery, false)
            newApps?.setSearchQuery(localQuery)
        }
        search.allowFocus = true
        if (needSelectExplore) {
            needSelectExplore = false
            viewPager?.setCurrentItem(AppListFragment.Source.AVAILABLE.ordinal, false)
        } else if (needSelectUpdates) {
            closeNewApps()
            needSelectUpdates = false
            selectUpdatesInternal(false)
        } else if (savedInstanceState?.containsKey(STATE_PAGE) == true) {
            viewPager?.setCurrentItem(savedInstanceState.getInt(STATE_PAGE), false)
        }
        // The first onPageSelected can arrive after layout. Restore the rail's checked
        // icon and label before drawing, without triggering a navigation action.
        viewPager?.let { pager ->
            val source = AppListFragment.Source.entries[pager.currentItem]
            (navigation as? NavigationRailView)?.menu?.findItem(source.titleResId)?.isChecked = true
            updateTitle(source)
        }
    }

    private val backAction: BackAction
        get() = when {
            newApps != null && viewModel.isSearchActionItemExpanded.value -> BackAction.CollapseSearchView
            newApps != null -> BackAction.CloseNewApps
            exploreFilter.filter.value.isActive -> BackAction.ClearFilter
            viewModel.isSearchActionItemExpanded.value -> BackAction.CollapseSearchView
            else -> BackAction.None
        }

    private fun performOnBackPressed() {
        when (backAction) {
            BackAction.CloseNewApps -> closeNewApps()
            BackAction.ClearFilter -> {
                exploreFilter.clear()
            }

            BackAction.CollapseSearchView -> {
                searchMenuItem?.collapseActionView()
            }

            BackAction.None -> {
                // should never be called
            }
        }
    }

    /** A restored pager can select Explore while its New apps screen is still open. */
    private fun updateTitle(source: AppListFragment.Source) {
        toolbar.title = getString(if (newApps != null) stringRes.new_applications else source.titleResId)
    }

    /** Center the visible glyphs on the back arrow, including after closing toolbar search. */
    private fun alignNewAppsTitle(bar: Toolbar) {
        val label = bar.children.filterIsInstance<TextView>().firstOrNull { it.text == bar.title }
            ?: return
        // The toolbar reuses its title view when returning to the tabs.
        if (newApps == null || label.layout == null || label.lineCount != 1) {
            label.translationY = 0f
            return
        }
        val text = label.text.toString()
        val bounds = Rect()
        label.paint.getTextBounds(text, 0, text.length, bounds)
        val center = label.top + label.baseline + bounds.exactCenterY()
        label.translationY = if (bounds.isEmpty || bounds.height() > bar.height) 0f else {
            bar.height / 2f - center
        }
    }

    internal fun selectUpdates() {
        closeNewApps()
        selectUpdatesInternal(true)
    }

    /** Selects the Explore tab: the search shortcut always opens the search there. */
    internal fun selectExplore() {
        closeNewApps()
        if (view != null) {
            viewPager?.setCurrentItem(AppListFragment.Source.AVAILABLE.ordinal, false)
        } else {
            needSelectExplore = true
        }
    }

    internal fun refreshRepositories(): Boolean = mainActivity.manualRefresh.request()

    internal fun updateAll() {
        whenShizukuReady { syncConnection.binder?.updateAllApps() }
    }

    internal fun updateApp(packageName: String) {
        whenShizukuReady { syncConnection.binder?.updateApp(packageName) }
    }

    /**
     * Runs [update] at once, unless Shizuku is the installer: then it asks for a missing
     * permission first, and explains why nothing is downloaded when Shizuku cannot be used.
     * Same check as the app page, which runs it before enqueueing the download.
     */
    private fun whenShizukuReady(update: suspend () -> Unit) {
        val context = context ?: return
        // A new choice replaces one that still waits for the permission.
        shizukuCheck?.cancel()
        // The permission request waits for the user: never block the main thread.
        shizukuCheck = lifecycleScope.launch {
            val shizukuState = checkShizuku(context, viewModel.installerType())
            if (shizukuState != null && shizukuState.check) {
                shizukuDialog(
                    context = context,
                    shizukuState = shizukuState,
                    openShizuku = { launchShizuku(context) },
                    switchInstaller = { viewModel.setDefaultInstaller() },
                ).show()
            } else {
                update()
            }
        }
    }

    private fun updateUpdateNotificationBlocker(activeSource: AppListFragment.Source) {
        val blockerFragment = if (!isHidden && activeSource == AppListFragment.Source.UPDATES) {
            productFragments.find { it.source == activeSource }
        } else {
            null
        }
        syncConnection.binder?.setUpdateNotificationBlocker(blockerFragment)
    }

    private fun selectUpdatesInternal(allowSmooth: Boolean) {
        if (view != null) {
            val viewPager = viewPager
            viewPager?.setCurrentItem(
                AppListFragment.Source.UPDATES.ordinal,
                allowSmooth && viewPager.isLaidOut,
            )
        } else {
            needSelectUpdates = true
        }
    }

    /** Space the list would gain now, excluding space already released by the slide. */
    internal val bottomBarSpace: Int
        get() {
            val bar = navigation ?: return 0
            if (bar is NavigationRailView) return 0
            return (bar.measuredHeight + (bar.layoutParams as ViewGroup.MarginLayoutParams).bottomMargin)
                .coerceAtLeast(0)
        }

    internal fun setListNavigationHidden(source: AppListFragment.Source, hidden: Boolean) {
        if (newApps == null && viewPager?.currentItem == source.ordinal) setNavigationHidden(hidden)
    }

    internal fun setNewAppsNavigationHidden(hidden: Boolean) {
        if (newApps != null) setNavigationHidden(hidden)
    }

    private fun setNavigationHidden(hidden: Boolean) {
        // The rail never hides, but the FABs follow the same scroll state in both orientations.
        val bar = navigation ?: return
        if (hidden == navigationHidden || bar.height == 0) return
        // A list jump (scroll to top, a new filter) reports its position during the layout pass.
        // The bar is laid out later in the same pass, which would drop its new margin and leave it
        // off screen: wait for the pass to end.
        if (bar.isInLayout) {
            bar.post { setNavigationHidden(hidden) }
            return
        }
        navigationHidden = hidden
        productFragments.forEach { it.setSearchFabVisible(!hidden) }
        newApps?.setSearchFabVisible(!hidden)
        if (bar is NavigationRailView) return

        // Slide with translationY, which redraws without a layout pass per frame (R-43). The
        // list gets the bar's space once the bar is out, and gives it back before it slides in.
        val animator = bar.animate()
        animator.cancel()
        if (!hidden && (bar.layoutParams as ViewGroup.MarginLayoutParams).bottomMargin != 0) {
            bar.updateLayoutParams<ViewGroup.MarginLayoutParams> { bottomMargin = 0 }
            bar.translationY = bar.height.toFloat()
        }
        animator
            .translationY(if (hidden) bar.height.toFloat() else 0f)
            .setDuration(resources.getInteger(android.R.integer.config_shortAnimTime).toLong())
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                if (navigationHidden) {
                    bar.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                        bottomMargin = -bar.height
                    }
                    bar.translationY = 0f
                }
            }
            .start()
    }

    internal fun openNewApps() {
        if (newApps != null || childFragmentManager.isStateSaved) return
        searchDebouncer.now { searchMenuItem?.collapseActionView() }
        val screen = NewAppsFragment()
        newApps = screen
        childFragmentManager.commitNow { add(R.id.page_content, screen, NEW_APPS) }
        updateHomeScreen()
    }

    private fun closeNewApps(animateExit: Boolean = false): Boolean {
        val screen = newApps ?: return false
        if (childFragmentManager.isStateSaved) return false
        if (!animateExit) newAppsBack?.reset()
        searchMenuItem?.collapseActionView()
        childFragmentManager.commitNow {
            if (animateExit) setCustomAnimations(0, R.animator.new_apps_exit)
            remove(screen)
        }
        newApps = null
        updateHomeScreen()
        return true
    }

    /** Keep Explore laid out behind the child screen, including its horizontal rail position. */
    private fun updateHomeScreen() {
        val showing = newApps != null
        val searching = searchMenuItem?.isActionViewExpanded == true
        viewPager?.isInvisible = showing
        menuSheetItem?.isVisible = !showing && !searching
        filterMenuItem?.isVisible = showing && !searching
        updateFilterButton(exploreFilter.filter.value.isActive)
        if (showing) {
            toolbar.logo = null
            toolbar.navigationIcon = toolbar.context.homeAsUp
            toolbar.setNavigationContentDescription(stringRes.back_to_explore)
            toolbar.setNavigationOnClickListener { closeNewApps() }
        } else {
            toolbar.navigationIcon = null
            toolbar.navigationContentDescription = null
            toolbar.setLogo(R.drawable.toolbar_app_logo)
        }
        val search = searchMenuItem?.actionView as FocusSearchView
        search.queryHint = getString(if (showing) stringRes.search_new_apps else stringRes.search)
        viewPager?.let { updateTitle(AppListFragment.Source.entries[it.currentItem]) }
        setNavigationHidden(false)
        refreshBackCallback()
    }

    /**
     * Back belongs to this page only while it is visible and no page is on top: the page
     * opened over the tabs handles it itself, and a back-gesture preview can reveal the tabs
     * while that page is still there. [MainActivity.refreshTabsBackCallback] calls this again
     * when the pages change, because a preview can leave the tabs visible: closing the last
     * page then causes no hidden change.
     */
    internal fun refreshBackCallback() {
        onBackPressedCallback?.isEnabled =
            !isHidden && !mainActivity.hasPageOnTop && backAction != BackAction.None
    }

    /**
     * The tabs are not rebuilt on the way back: [hidden] is false again when the page over them
     * closes. The updates notification is blocked only while the Updates list is on screen.
     */
    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (hidden) newAppsBack?.reset()
        refreshBackCallback()
        if (view == null) return
        // The toolbar, the title and the arrow follow the state this page kept while covered.
        if (!hidden) updateHomeScreen()
        val source = viewPager?.currentItem?.let { AppListFragment.Source.entries[it] }
        if (source != null) updateUpdateNotificationBlocker(source)
    }

    private fun updateFilterButton(active: Boolean) {
        filterMenuItem?.actionView?.let { button ->
            button.isActivated = active
            ViewCompat.setStateDescription(button, if (active) getString(stringRes.filter_active) else null)
        }
    }

    internal fun openFilters() {
        if (childFragmentManager.findFragmentByTag(FilterSheet.TAG) == null) {
            FilterSheet().show(childFragmentManager, FilterSheet.TAG)
        }
    }

    internal fun openSearch() {
        val item = searchMenuItem ?: return
        if (item.isActionViewExpanded) {
            (item.actionView as FocusSearchView).isIconified = false
        } else {
            item.expandActionView()
        }
    }

    /** Closes the toolbar search, for when another destination takes over from a shortcut. */
    internal fun closeSearch() {
        searchMenuItem?.takeIf { it.isActionViewExpanded }?.collapseActionView()
    }

    /**
     * Opens the toolbar search. A blank query opens an empty search, for the launcher shortcut;
     * a real query also fills it, for the app search deep links.
     */
    fun activateSearch(query: String?) {
        if (isResumed) {
            closeNewApps()
            val searchMenuItem = searchMenuItem!!
            searchMenuItem.expandActionView()

            if (!query.isNullOrBlank()) {
                val searchView = searchMenuItem.actionView as FocusSearchView
                searchView.setQuery(query, true)
            }
        } else if (query != null) {
            pendingSearchQuery = query
        }
    }

    private fun scrollActiveListToTop() {
        val screen = newApps
        if (screen != null) {
            screen.scrollToTop()
            return
        }
        val currentItem = viewPager?.currentItem ?: return
        productFragments.firstOrNull { it.source.ordinal == currentItem }?.scrollToTop()
    }

    private fun setSearchQuery(query: String?) {
        val newSearchQuery = query.orEmpty()
        newApps?.let {
            it.setSearchQuery(newSearchQuery)
            return
        }
        searchQuery = newSearchQuery
        productFragments.forEach { it.setSearchQuery(newSearchQuery) }
    }

    private val pageChangeCallback = object : ViewPager2.OnPageChangeCallback() {
        override fun onPageSelected(position: Int) {
            setNavigationHidden(false)
            val source = AppListFragment.Source.entries[position]
            navigation?.menu?.findItem(source.titleResId)?.isChecked = true
            updateTitle(source)
            updateUpdateNotificationBlocker(source)
        }

        override fun onPageScrollStateChanged(state: Int) {
            val source = AppListFragment.Source.entries[viewPager!!.currentItem]
            if (state == ViewPager2.SCROLL_STATE_IDLE) {
                // onPageSelected can be called earlier than fragments created
                updateUpdateNotificationBlocker(source)
            }
        }
    }
}
