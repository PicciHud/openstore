package com.looker.droidify.ui.tabsFragment

import android.annotation.SuppressLint
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.widget.PopupMenu
import androidx.appcompat.widget.SearchView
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
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.chip.Chip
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
        val sectionContent = view.sectionContent
        val searchBar = view.searchBar
        val sectionChips = view.sectionChips
    }

    private var searchMenuItem: MenuItem? = null
    private var layout: Layout? = null
    private var chipsAdapter: SectionChipsAdapter? = null
    private var repositorySections: List<ProductItem.Section.Repository> = emptyList()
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
                            setSearchBarShown(false)
                            // Typing three letters starts the fuzzy search: have its index ready.
                            lifecycleScope.launch(Dispatchers.IO) {
                                Database.ProductAdapter.warmSearchIndex()
                            }
                            return true
                        }

                        override fun onMenuItemActionCollapse(item: MenuItem): Boolean {
                            viewModel.isSearchActionItemExpanded.value = false
                            setSearchBarShown(true)
                            return true
                        }
                    },
                )
                .apply { isVisible = false }
        }

        searchQuery = savedInstanceState?.getString(STATE_SEARCH_QUERY).orEmpty()
        setSearchQuery(searchQuery)

        val toolbarExtra = fragmentBinding.toolbarExtra
        toolbarExtra.addView(tabsBinding.root)
        tabsBinding.searchBar.setOnClickListener { openSearch() }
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
        chipsAdapter = SectionChipsAdapter(
            onSection = viewModel::setSection,
            onRepositories = { showRepositoryFilter(repositorySections) },
            sectionName = ::sectionName,
            repositoriesLabel = getString(stringRes.repositories),
        ).also { layout.sectionChips.adapter = it }
        setSearchBarShown(!viewModel.isSearchActionItemExpanded.value)

        for (source in AppListFragment.Source.entries) {
            val icon = when (source) {
                AppListFragment.Source.AVAILABLE -> R.drawable.ic_public
                AppListFragment.Source.INSTALLED -> R.drawable.ic_list
                AppListFragment.Source.UPDATES -> R.drawable.ic_download
            }
            navigation.menu.add(0, source.titleResId, source.ordinal, source.titleResId).setIcon(icon)
        }
        navigation.menu.add(1, stringRes.show_more, navigation.menu.size(), stringRes.show_more)
            .setIcon(R.drawable.ic_more_vert)
        navigation.setOnItemSelectedListener { item ->
            if (item.itemId == stringRes.show_more) {
                val anchor = navigation.findViewById<View>(item.itemId)
                PopupMenu(anchor.context, anchor).apply {
                    menu.add(stringRes.favourites).setOnMenuItemClickListener {
                        mainActivity.navigateFavourites()
                        true
                    }
                    menu.add(stringRes.repositories).setOnMenuItemClickListener {
                        mainActivity.navigateRepositories()
                        true
                    }
                    menu.add(stringRes.settings).setOnMenuItemClickListener {
                        mainActivity.navigatePreferences()
                        true
                    }
                }.show()
                false
            } else {
                viewPager?.currentItem = item.order
                true
            }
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
        super.onDestroyView()

        searchMenuItem = null
        layout?.navigation?.animate()?.cancel()
        layout = null
        chipsAdapter = null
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
     * Category chips (All first) and, when there are repositories, a repository filter chip that
     * opens a choice. The current section is one category or one repository, as before. The chips
     * are a list, so only the visible ones are created: there can be a hundred categories.
     */
    private fun updateSections(sections: List<ProductItem.Section>) {
        repositorySections = sections.filterIsInstance<ProductItem.Section.Repository>()
        chipsAdapter?.submit(
            hasRepositories = repositorySections.isNotEmpty(),
            sections = sections.filter { it !is ProductItem.Section.Repository },
            current = viewModel.currentSection.value,
        )
    }

    private fun updateSection(section: ProductItem.Section) {
        val adapter = chipsAdapter
        if (adapter != null) {
            adapter.current = section
            // Bring the selected chip into view, for example after a restore or a deep link.
            val position = adapter.positionOf(section)
            if (position >= 0) layout?.sectionChips?.smoothScrollToPosition(position)
        }
        productFragments.filter { it.source.sections }.forEach { it.setSection(section) }
    }

    private fun showRepositoryFilter(repositories: List<ProductItem.Section.Repository>) {
        val current = viewModel.currentSection.value
        val names = buildList<CharSequence> {
            add(getString(stringRes.all_repositories))
            repositories.mapTo(this) { it.name }
        }
        val checked = repositories.indexOfFirst { it == current } + 1
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(stringRes.repositories)
            .setSingleChoiceItems(names.toTypedArray(), checked) { dialog, which ->
                viewModel.setSection(
                    if (which == 0) ProductItem.Section.All else repositories[which - 1],
                )
                dialog.dismiss()
            }
            .setNegativeButton(stringRes.cancel, null)
            .setOnDismissListener { chipsAdapter?.refresh() }
            .show()
    }

    private fun sectionName(section: ProductItem.Section): String = when (section) {
        is ProductItem.Section.All -> getString(stringRes.all_applications)
        is ProductItem.Section.Category -> section.name
        is ProductItem.Section.Repository -> section.name
    }

    internal fun setListNavigationHidden(source: AppListFragment.Source, hidden: Boolean) {
        if (viewPager?.currentItem == source.ordinal) setNavigationHidden(hidden)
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

    /**
     * The search bar of Explore only opens the search of the toolbar: while that search is open the
     * bar is hidden, so there are not two search fields, and the area keeps only the chips.
     */
    private fun setSearchBarShown(shown: Boolean) {
        val layout = layout ?: return
        layout.searchBar.isVisible = shown
        val target = resources.getDimensionPixelSize(
            if (shown) R.dimen.explore_header_full else R.dimen.explore_header_chips,
        )
        layout.sectionContent.updateLayoutParams { height = target }
        // Same rule as onPageScrolled, for the page that is shown now.
        val page = viewPager?.currentItem ?: return
        val sectionsShown = AppListFragment.Source.entries[page].sections
        layout.sectionLayout.updateLayoutParams { height = if (sectionsShown) target else 0 }
    }

    private fun setSearchQuery(query: String?) {
        val newSearchQuery = query.orEmpty()
        searchQuery = newSearchQuery
        _tabsBinding?.searchBar?.text = newSearchQuery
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

    /** The chips of [updateSections]: the repository filter first, when there is one. */
    private class SectionChipsAdapter(
        private val onSection: (ProductItem.Section) -> Unit,
        private val onRepositories: () -> Unit,
        private val sectionName: (ProductItem.Section) -> String,
        private val repositoriesLabel: String,
    ) : RecyclerView.Adapter<SectionChipsAdapter.ViewHolder>() {

        class ViewHolder(val chip: Chip) : RecyclerView.ViewHolder(chip)

        private var hasRepositories = false
        private var sections: List<ProductItem.Section> = emptyList()

        var current: ProductItem.Section = ProductItem.Section.All
            set(value) {
                if (field != value) {
                    field = value
                    refresh()
                }
            }

        @SuppressLint("NotifyDataSetChanged")
        fun submit(
            hasRepositories: Boolean,
            sections: List<ProductItem.Section>,
            current: ProductItem.Section,
        ) {
            this.hasRepositories = hasRepositories
            this.sections = sections
            this.current = current
            notifyDataSetChanged()
        }

        /** Binds the checked state again, also after a click on the chip already checked. */
        fun refresh() = notifyItemRangeChanged(0, itemCount)

        fun positionOf(section: ProductItem.Section): Int = when {
            section is ProductItem.Section.Repository -> if (hasRepositories) 0 else -1
            else -> sections.indexOf(section).let { if (it < 0) it else it + offset }
        }

        private val offset get() = if (hasRepositories) 1 else 0

        override fun getItemCount(): Int = sections.size + offset

        override fun getItemViewType(position: Int): Int =
            if (hasRepositories && position == 0) {
                R.layout.section_repository_chip
            } else {
                R.layout.section_chip
            }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val chip = LayoutInflater.from(parent.context).inflate(viewType, parent, false) as Chip
            return ViewHolder(chip).apply {
                if (viewType == R.layout.section_repository_chip) {
                    chip.closeIconContentDescription = repositoriesLabel
                    chip.setOnClickListener { onRepositories() }
                    chip.setOnCloseIconClickListener { onRepositories() }
                } else {
                    chip.setOnClickListener {
                        val position = bindingAdapterPosition
                        if (position == RecyclerView.NO_POSITION) return@setOnClickListener
                        onSection(sections[position - offset])
                        // A click toggles the chip: bind the state of the current section again.
                        notifyItemChanged(position)
                    }
                }
            }
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val chip = holder.chip
            if (getItemViewType(position) == R.layout.section_repository_chip) {
                val repository = current as? ProductItem.Section.Repository
                chip.text = repository?.name ?: repositoriesLabel
                chip.isChecked = repository != null
            } else {
                val section = sections[position - offset]
                chip.text = sectionName(section)
                chip.isChecked = section == current
            }
        }
    }
}
