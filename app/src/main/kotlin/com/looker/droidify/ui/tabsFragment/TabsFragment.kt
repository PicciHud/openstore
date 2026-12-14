package com.looker.droidify.ui.tabsFragment

import android.animation.ValueAnimator
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityManager
import android.view.animation.DecelerateInterpolator
import androidx.activity.OnBackPressedCallback
import androidx.annotation.StringRes
import androidx.appcompat.widget.SearchView
import androidx.core.animation.doOnEnd
import androidx.core.content.getSystemService
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnLayout
import androidx.core.view.isGone
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.navigation.NavigationBarView
import com.google.android.material.navigationrail.NavigationRailView
import com.looker.droidify.R
import com.looker.droidify.database.Database
import com.looker.droidify.databinding.TabsContentBinding
import com.looker.droidify.databinding.TabsToolbarBinding
import com.looker.droidify.model.ProductItem
import com.looker.droidify.service.Connection
import com.looker.droidify.service.SyncService
import com.looker.droidify.ui.ScreenFragment
import com.looker.droidify.ui.appList.AppListFragment
import com.looker.droidify.utility.common.Debouncer
import com.looker.droidify.utility.common.device.Huawei
import com.looker.droidify.utility.common.sdkAbove
import com.looker.droidify.utility.extension.mainActivity
import com.looker.droidify.widget.FocusSearchView
import dagger.hilt.android.AndroidEntryPoint
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import com.looker.droidify.R.string as stringRes

@AndroidEntryPoint
class TabsFragment : ScreenFragment() {

    enum class BackAction {
        ProductAll,
        CollapseSearchView,
        None,
    }

    private var _tabsBinding: TabsToolbarBinding? = null
    private val tabsBinding get() = _tabsBinding!!

    private val viewModel: TabsViewModel by viewModels()

    companion object {
        private const val STATE_PAGE = "homePage"
        private const val STATE_SEARCH_FOCUSED = "searchFocused"
        private const val STATE_SEARCH_QUERY = "searchQuery"
        private const val SEARCH_DEBOUNCE_MILLIS = 300L
    }

    private class Layout(view: TabsToolbarBinding, val navigation: NavigationBarView) {
        val sectionLayout = view.sectionLayout
        val repositoryChip = view.repositoryChip.root
        val categoryChip = view.categoryChip.root
    }

    private var searchMenuItem: MenuItem? = null
    private var menuSheetItem: MenuItem? = null
    private var layout: Layout? = null
    private var repositorySections: List<ProductItem.Section.Repository> = emptyList()
    private var categorySections: List<ProductItem.Section.Category> = emptyList()
    private var viewPager: ViewPager2? = null
    private var onBackPressedCallback: OnBackPressedCallback? = null

    private var searchQuery = ""
    private var pendingSearchQuery: String? = null
    private val searchDebouncer by lazy { Debouncer(lifecycleScope, SEARCH_DEBOUNCE_MILLIS) }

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

    // Top area of Explore (toolbar and chips): 0 shown, 1 hidden; see setHeaderHidden.
    private var headerFraction = 0f
    private var headerTarget = 0f
    private var headerAnimator: ValueAnimator? = null
    private var headerOffset = 0
    private val _headerExpanded = MutableStateFlow(true)

    /** Whether the top area is fully shown: pull to refresh starts only then. */
    internal val headerExpanded: StateFlow<Boolean> = _headerExpanded.asStateFlow()

    private var needSelectUpdates = false

    private val productFragments: Sequence<AppListFragment>
        get() = if (host == null) {
            emptySequence()
        } else {
            childFragmentManager.fragments.asSequence().mapNotNull { it as? AppListFragment }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        _tabsBinding = TabsToolbarBinding.inflate(layoutInflater)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        syncConnection.bind(requireContext())

        mainActivity.onToolbarCreated(toolbar)
        toolbar.setLogo(R.drawable.toolbar_app_logo)
        toolbar.title = getString(stringRes.application_name)
        // Move focus from SearchView to Toolbar
        toolbar.isFocusable = true

        val searchView = FocusSearchView(toolbar.context).apply {
            maxWidth = Int.MAX_VALUE
            queryHint = getString(stringRes.search)
            setOnQueryTextListener(
                object : SearchView.OnQueryTextListener {
                    override fun onQueryTextSubmit(query: String?): Boolean {
                        clearFocus()
                        if (isResumed) searchDebouncer.now { setSearchQuery(query) }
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
                            setHeaderHidden(false)
                            menuSheetItem?.isVisible = false
                            // Typing three letters starts the fuzzy search: have its index ready.
                            lifecycleScope.launch(Dispatchers.IO) {
                                Database.ProductAdapter.warmSearchIndex()
                            }
                            return true
                        }

                        override fun onMenuItemActionCollapse(item: MenuItem): Boolean {
                            viewModel.isSearchActionItemExpanded.value = false
                            menuSheetItem?.isVisible = true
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
                        HomeMenuSheet().show(childFragmentManager, HomeMenuSheet.TAG)
                    }
                    true
                }
        }

        searchQuery = savedInstanceState?.getString(STATE_SEARCH_QUERY).orEmpty()
        setSearchQuery(searchQuery)

        val toolbarExtra = fragmentBinding.toolbarExtra
        toolbarExtra.addView(tabsBinding.root)
        val home = TabsContentBinding.inflate(layoutInflater, fragmentBinding.fragmentContent, true)
        val content = home.pageContent
        // A bottom bar in portrait, a navigation rail in landscape (layout-land/tabs_content.xml).
        val navigation = home.root.findViewById<NavigationBarView>(R.id.bottom_navigation)
        val rail = navigation is NavigationRailView
        // Material sizes the active indicator of each item one frame after the first layout, so
        // the first frame shows icons and labels a few pixels higher. Show the items from the
        // second frame: the container behind has the same color as the bar.
        navigation.alpha = 0f
        navigation.doOnLayout { bar -> bar.post { bar.alpha = 1f } }
        val layout = Layout(tabsBinding, navigation)
        this.layout = layout
        with(layout.repositoryChip) {
            closeIconContentDescription = getString(stringRes.repositories)
            setOnClickListener { showRepositoryFilter() }
            setOnCloseIconClickListener { showRepositoryFilter() }
        }
        with(layout.categoryChip) {
            closeIconContentDescription = getString(stringRes.categories)
            setOnClickListener { showCategoryFilter() }
            setOnCloseIconClickListener { showCategoryFilter() }
        }
        bindSectionChips()

        for (source in AppListFragment.Source.entries) {
            val icon = when (source) {
                AppListFragment.Source.AVAILABLE -> R.drawable.ic_public
                AppListFragment.Source.INSTALLED -> R.drawable.ic_list
                AppListFragment.Source.UPDATES -> R.drawable.ic_download
            }
            navigation.menu.add(0, source.titleResId, source.ordinal, source.titleResId).setIcon(icon)
        }
        navigation.setOnItemSelectedListener { item ->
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

        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.CREATED) {
                launch {
                    viewModel.sections.collect(::updateSections)
                }
                launch {
                    viewModel.currentSection.collect(::updateSection)
                }
                launch {
                    viewModel.updatesCount.collect { count ->
                        layout?.navigation
                            ?.getOrCreateBadge(AppListFragment.Source.UPDATES.titleResId)
                            ?.apply {
                                isVisible = count > 0
                                number = count
                            }
                    }
                }
                launch {
                    viewModel.allowHomeScreenSwiping.collect {
                        viewPager?.isUserInputEnabled = it
                    }
                }
                launch {
                    viewModel.backAction.collect {
                        onBackPressedCallback?.isEnabled = it != BackAction.None
                    }
                }
                launch {
                    SyncService.syncState.collect {
                        when (it) {
                            is SyncService.State.Connecting -> {
                                tabsBinding.syncState.isVisible = true
                                tabsBinding.syncState.isIndeterminate = true
                            }

                            SyncService.State.Finish -> {
                                tabsBinding.syncState.isGone = true
                            }

                            is SyncService.State.Syncing -> {
                                tabsBinding.syncState.isVisible = true
                                tabsBinding.syncState.setProgressCompat(it.progress, true)
                            }
                        }
                    }
                }
            }
        }

        onBackPressedCallback = object : OnBackPressedCallback(enabled = false) {
            override fun handleOnBackPressed() {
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

    override fun onDestroyView() {
        headerAnimator?.cancel()
        headerAnimator = null
        headerFraction = 0f
        headerTarget = 0f
        headerOffset = 0
        _headerExpanded.value = true
        super.onDestroyView()

        searchMenuItem = null
        menuSheetItem = null
        layout?.navigation?.animate()?.cancel()
        layout = null
        navigationHidden = false
        viewPager?.unregisterOnPageChangeCallback(pageChangeCallback)
        viewPager = null

        syncConnection.unbind(requireContext())

        _tabsBinding = null
        onBackPressedCallback = null
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        viewPager?.let { outState.putInt(STATE_PAGE, it.currentItem) }
        outState.putBoolean(STATE_SEARCH_FOCUSED, searchMenuItem?.actionView?.hasFocus() == true)
        outState.putString(STATE_SEARCH_QUERY, searchQuery)
    }

    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)

        (searchMenuItem?.actionView as FocusSearchView).allowFocus = true
        if (needSelectUpdates) {
            needSelectUpdates = false
            selectUpdatesInternal(false)
        } else if (savedInstanceState?.containsKey(STATE_PAGE) == true) {
            viewPager?.setCurrentItem(savedInstanceState.getInt(STATE_PAGE), false)
        }
    }

    private fun performOnBackPressed() {
        when (viewModel.backAction.value) {
            BackAction.ProductAll -> {
                viewModel.setSection(ProductItem.Section.All)
            }

            BackAction.CollapseSearchView -> {
                searchMenuItem?.collapseActionView()
            }

            BackAction.None -> {
                // should never be called
            }
        }
    }

    internal fun selectUpdates() = selectUpdatesInternal(true)

    internal fun refreshRepositories(): Boolean = mainActivity.manualRefresh.request()

    internal fun updateAll() {
        lifecycleScope.launch { syncConnection.binder?.updateAllApps() }
    }

    internal fun updateApp(packageName: String) {
        lifecycleScope.launch { syncConnection.binder?.updateApp(packageName) }
    }

    private fun updateUpdateNotificationBlocker(activeSource: AppListFragment.Source) {
        val blockerFragment = if (activeSource == AppListFragment.Source.UPDATES) {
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

    /**
     * Two chips filter Explore, each opening a choice: one repository, when there are
     * repositories, and one category (All apps first). The current section is one category or one
     * repository, as before.
     */
    private fun updateSections(sections: List<ProductItem.Section>) {
        repositorySections = sections.filterIsInstance<ProductItem.Section.Repository>()
        categorySections = sections.filterIsInstance<ProductItem.Section.Category>()
        bindSectionChips()
    }

    private fun updateSection(section: ProductItem.Section) {
        bindSectionChips()
        productFragments.filter { it.source.sections }.forEach { it.setSection(section) }
    }

    /**
     * Shows the current section on the chips. Also called after a click, which toggles the checked
     * state of a filter chip, and when a choice is dismissed.
     */
    private fun bindSectionChips() {
        val layout = layout ?: return
        val current = viewModel.currentSection.value
        with(layout.repositoryChip) {
            val repository = current as? ProductItem.Section.Repository
            isVisible = repositorySections.isNotEmpty()
            text = repository?.name ?: getString(stringRes.repositories)
            isChecked = repository != null
        }
        with(layout.categoryChip) {
            val category = current as? ProductItem.Section.Category
            isVisible = categorySections.isNotEmpty()
            text = category?.name ?: getString(stringRes.all_applications)
            isChecked = category != null
        }
    }

    private fun showRepositoryFilter() {
        showSectionChoice(
            title = stringRes.repositories,
            allLabel = getString(stringRes.all_repositories),
            sections = repositorySections,
        )
    }

    private fun showCategoryFilter() {
        showSectionChoice(
            title = stringRes.categories,
            allLabel = getString(stringRes.all_applications),
            sections = categorySections,
        )
    }

    /** A single choice of [sections] after an "all" item; the list scrolls when it is long. */
    private fun showSectionChoice(
        @StringRes title: Int,
        allLabel: String,
        sections: List<ProductItem.Section>,
    ) {
        val current = viewModel.currentSection.value
        val names = buildList<CharSequence> {
            add(allLabel)
            sections.mapTo(this) { sectionName(it) }
        }
        val checked = sections.indexOfFirst { it == current } + 1
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(title)
            .setSingleChoiceItems(names.toTypedArray(), checked) { dialog, which ->
                viewModel.setSection(
                    if (which == 0) ProductItem.Section.All else sections[which - 1],
                )
                dialog.dismiss()
            }
            .setNegativeButton(stringRes.cancel, null)
            .setOnDismissListener { bindSectionChips() }
            .show()
    }

    private fun sectionName(section: ProductItem.Section): String = when (section) {
        is ProductItem.Section.All -> getString(stringRes.all_applications)
        is ProductItem.Section.Category -> section.name
        is ProductItem.Section.Repository -> section.name
    }

    internal fun setListNavigationHidden(source: AppListFragment.Source, hidden: Boolean) {
        if (viewPager?.currentItem != source.ordinal) return
        setNavigationHidden(hidden)
        if (source == AppListFragment.Source.AVAILABLE) setHeaderHidden(hidden)
    }

    /**
     * Hides the top area of Explore (toolbar with title and gear, and the chips) while the list
     * scrolls down, and shows it again on scrolling up, at the top of the list, on another page and
     * when the search opens. It stays while the search is open and with TalkBack touch exploration,
     * so its controls are always reachable.
     */
    private fun setHeaderHidden(hidden: Boolean) {
        val target = if (hidden && canHideHeader()) 1f else 0f
        if (target == headerTarget && (headerAnimator != null || headerFraction == target)) return
        headerTarget = target
        headerAnimator?.cancel()
        headerAnimator = ValueAnimator.ofFloat(headerFraction, target).apply {
            duration = resources.getInteger(android.R.integer.config_shortAnimTime).toLong()
            interpolator = DecelerateInterpolator()
            addUpdateListener { applyHeaderFraction(it.animatedValue as Float) }
            doOnEnd { if (headerAnimator === it) headerAnimator = null }
            start()
        }
    }

    private fun canHideHeader(): Boolean =
        viewPager?.currentItem == AppListFragment.Source.AVAILABLE.ordinal &&
            !viewModel.isSearchActionItemExpanded.value &&
            requireContext().getSystemService<AccessibilityManager>()
                ?.isTouchExplorationEnabled != true

    /**
     * Slides the toolbar and the chips up by a negative top margin: the app bar loses that height
     * and the list below takes it. The part that moved above the app bar is clipped, so nothing is
     * drawn under the status bar. The sync progress, under the chips, stays.
     */
    private fun applyHeaderFraction(fraction: Float) {
        headerFraction = fraction
        if (view == null) return
        val toolbar = fragmentBinding.toolbar
        val extra = fragmentBinding.toolbarExtra
        val toolbarHeight = toolbar.height
        if (toolbarHeight == 0) return
        val sectionHeight = layout?.sectionLayout?.layoutParams?.height?.coerceAtLeast(0) ?: 0
        val offset = (fraction * (toolbarHeight + sectionHeight)).roundToInt()
        // The list grows or shrinks at its top edge: scroll it by the same amount, so the rows stay
        // where they are and only the top area moves.
        val delta = offset - headerOffset
        headerOffset = offset
        productFragments.find { it.source == AppListFragment.Source.AVAILABLE }?.followHeader(-delta)
        toolbar.updateLayoutParams<ViewGroup.MarginLayoutParams> { topMargin = -offset }
        toolbar.clipBounds = if (offset > 0) {
            Rect(0, offset.coerceAtMost(toolbarHeight), toolbar.width, toolbarHeight)
        } else {
            null
        }
        extra.clipBounds = if (offset > toolbarHeight) {
            Rect(0, offset - toolbarHeight, extra.width, Short.MAX_VALUE.toInt())
        } else {
            null
        }
        _headerExpanded.value = offset == 0
    }

    private fun setNavigationHidden(hidden: Boolean) {
        // The rail never hides: it takes no height from the list.
        val bar = layout?.navigation?.takeIf { it !is NavigationRailView } ?: return
        if (hidden == navigationHidden || bar.height == 0) return
        navigationHidden = hidden
        productFragments.forEach { it.setSearchFabVisible(!hidden) }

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

    internal fun openSearch() {
        val item = searchMenuItem ?: return
        if (item.isActionViewExpanded) {
            (item.actionView as FocusSearchView).isIconified = false
        } else {
            item.expandActionView()
        }
    }

    fun activateSearch(query: String?) {
        if (query.isNullOrBlank()) return

        if (isResumed) {
            val searchMenuItem = searchMenuItem!!
            searchMenuItem.expandActionView()

            val searchView = searchMenuItem.actionView as FocusSearchView
            searchView.setQuery(query, true)
        } else {
            pendingSearchQuery = query
        }
    }

    private fun setSearchQuery(query: String?) {
        val newSearchQuery = query.orEmpty()
        searchQuery = newSearchQuery
        productFragments.forEach { it.setSearchQuery(newSearchQuery) }
    }

    private val pageChangeCallback = object : ViewPager2.OnPageChangeCallback() {
        override fun onPageScrolled(
            position: Int,
            positionOffset: Float,
            positionOffsetPixels: Int,
        ) {
            val layout = layout!!
            val fromSections = AppListFragment.Source.entries[position].sections
            val toSections = if (positionOffset <= 0f) {
                fromSections
            } else {
                AppListFragment.Source.entries[position + 1].sections
            }
            val offset = if (fromSections != toSections) {
                if (fromSections) 1f - positionOffset else positionOffset
            } else {
                if (fromSections) 1f else 0f
            }
            assert(layout.sectionLayout.childCount == 1)
            val child = layout.sectionLayout.getChildAt(0)
            val height = child.layoutParams.height
            assert(height > 0)
            val currentHeight = (offset * height).roundToInt()
            if (layout.sectionLayout.layoutParams.height != currentHeight) {
                layout.sectionLayout.layoutParams.height = currentHeight
                layout.sectionLayout.requestLayout()
            }
        }

        override fun onPageSelected(position: Int) {
            setNavigationHidden(false)
            setHeaderHidden(false)
            val source = AppListFragment.Source.entries[position]
            layout?.navigation?.menu?.findItem(source.titleResId)?.isChecked = true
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
