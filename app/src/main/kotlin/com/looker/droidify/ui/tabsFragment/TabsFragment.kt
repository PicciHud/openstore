package com.looker.droidify.ui.tabsFragment

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.widget.PopupMenu
import androidx.appcompat.widget.SearchView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isGone
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.navigation.NavigationBarView
import com.google.android.material.navigationrail.NavigationRailView
import com.google.android.material.elevation.SurfaceColors
import com.google.android.material.shape.MaterialShapeDrawable
import com.google.android.material.shape.ShapeAppearanceModel
import com.looker.droidify.R
import com.looker.droidify.databinding.TabsContentBinding
import com.looker.droidify.databinding.TabsToolbarBinding
import com.looker.droidify.datastore.extension.sortOrderName
import com.looker.droidify.datastore.model.SortOrder
import com.looker.droidify.datastore.model.supportedSortOrders
import com.looker.droidify.model.ProductItem
import com.looker.droidify.service.Connection
import com.looker.droidify.service.SyncService
import com.looker.droidify.ui.ScreenFragment
import com.looker.droidify.ui.appList.AppListFragment
import com.looker.droidify.utility.common.Debouncer
import com.looker.droidify.utility.common.device.Huawei
import com.looker.droidify.utility.common.extension.dp
import com.looker.droidify.utility.common.extension.getMutatedIcon
import com.looker.droidify.utility.common.extension.selectableBackground
import com.looker.droidify.utility.common.extension.systemBarsPadding
import com.looker.droidify.utility.common.sdkAbove
import com.looker.droidify.utility.extension.mainActivity
import com.looker.droidify.utility.extension.resources.sizeScaled
import com.looker.droidify.widget.DividerConfiguration
import com.looker.droidify.widget.FocusSearchView
import com.looker.droidify.widget.StableRecyclerAdapter
import com.looker.droidify.widget.addDivider
import dagger.hilt.android.AndroidEntryPoint
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import com.looker.droidify.R.string as stringRes

@AndroidEntryPoint
class TabsFragment : ScreenFragment() {

    enum class BackAction {
        ProductAll,
        CollapseSearchView,
        HideSections,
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
        private const val STATE_SHOW_SECTIONS = "showSections"
    }

    private class Layout(view: TabsToolbarBinding, val navigation: NavigationBarView) {
        val sectionLayout = view.sectionLayout
        val sectionChange = view.sectionChange
        val sectionName = view.sectionName
        val sectionIcon = view.sectionIcon
    }

    private var searchMenuItem: MenuItem? = null
    private var sortOrderMenu: Pair<MenuItem, List<MenuItem>>? = null
    private var layout: Layout? = null
    private var sectionsList: RecyclerView? = null
    private var sectionsAdapter: SectionsAdapter? = null
    private var viewPager: ViewPager2? = null
    private var onBackPressedCallback: OnBackPressedCallback? = null

    private var showSections = false
        set(value) {
            if (field != value) {
                field = value
                viewModel.showSections.value = value
                layout?.navigation?.menu?.setGroupEnabled(0, !value)
                layout?.sectionIcon?.scaleY = if (value) -1f else 1f
                if (((sectionsList?.parent as? View)?.height ?: 0) > 0) {
                    animateSectionsList()
                }
            }
        }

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

    private var sectionsAnimator: ValueAnimator? = null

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

        sectionsAdapter = SectionsAdapter {
            if (showSections) {
                viewModel.setSection(it)
                sectionsList?.scrollToPosition(0)
                showSections = false
            }
        }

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
                            return true
                        }

                        override fun onMenuItemActionCollapse(item: MenuItem): Boolean {
                            viewModel.isSearchActionItemExpanded.value = false
                            return true
                        }
                    },
                )
                .apply { isVisible = false }

            sortOrderMenu = addSubMenu(0, 0, 0, stringRes.sorting_order)
                .setIcon(toolbar.context.getMutatedIcon(R.drawable.ic_sort))
                .let { menu ->
                    menu.item.setShowAsActionFlags(MenuItem.SHOW_AS_ACTION_ALWAYS)
                    val menuItems = supportedSortOrders().map { sortOrder ->
                        menu.add(context.sortOrderName(sortOrder))
                            .setOnMenuItemClickListener {
                                viewModel.setSortOrder(sortOrder)
                                true
                            }
                    }
                    menu.setGroupCheckable(0, true, true)
                    Pair(menu.item, menuItems)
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
        val layout = Layout(tabsBinding, navigation)
        this.layout = layout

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
        showSections = (savedInstanceState?.getByte(STATE_SHOW_SECTIONS)?.toInt() ?: 0) != 0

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
                    viewModel.sortOrder.collect(::updateOrder)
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

        val backgroundPath = ShapeAppearanceModel.builder()
            .setAllCornerSizes(
                context?.resources?.getDimension(R.dimen.shape_large_corner) ?: 0F,
            )
            .build()
        val sectionBackground = MaterialShapeDrawable(backgroundPath)
        val color = SurfaceColors.SURFACE_3.getColor(requireContext())
        sectionBackground.fillColor = ColorStateList.valueOf(color)
        val sectionsList = RecyclerView(toolbar.context).apply {
            id = R.id.sections_list
            layoutManager = LinearLayoutManager(context)
            isMotionEventSplittingEnabled = false
            isVerticalScrollBarEnabled = false
            setHasFixedSize(true)
            adapter = sectionsAdapter
            sectionsAdapter?.let { addDivider(it::configureDivider) }
            background = sectionBackground
            elevation = 4.dp.toFloat()
            content.addView(this)
            val margins = 8.dp
            (layoutParams as ViewGroup.MarginLayoutParams).setMargins(margins, margins, margins, 0)
            visibility = View.GONE
            systemBarsPadding(fabPadding = 0)
        }
        this.sectionsList = sectionsList

        var lastContentHeight = -1
        content.addOnLayoutChangeListener { _, _, top, _, bottom, _, _, _, _ ->
            val initial = lastContentHeight <= 0
            val contentHeight = bottom - top
            if (lastContentHeight != contentHeight) {
                lastContentHeight = contentHeight
                if (initial) {
                    sectionsList.layoutParams.height = if (showSections) contentHeight else 0
                    sectionsList.isVisible = showSections
                    sectionsList.requestLayout()
                } else {
                    animateSectionsList()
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
        sortOrderMenu = null
        layout?.navigation?.animate()?.cancel()
        layout = null
        sectionsList = null
        sectionsAdapter = null
        navigationHidden = false
        viewPager?.unregisterOnPageChangeCallback(pageChangeCallback)
        viewPager = null

        syncConnection.unbind(requireContext())
        sectionsAnimator?.cancel()
        sectionsAnimator = null

        _tabsBinding = null
        onBackPressedCallback = null
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        viewPager?.let { outState.putInt(STATE_PAGE, it.currentItem) }
        outState.putBoolean(STATE_SEARCH_FOCUSED, searchMenuItem?.actionView?.hasFocus() == true)
        outState.putString(STATE_SEARCH_QUERY, searchQuery)
        outState.putByte(STATE_SHOW_SECTIONS, if (showSections) 1 else 0)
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

            BackAction.HideSections -> {
                showSections = false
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

    private fun updateOrder(sortOrder: SortOrder) {
        sortOrderMenu!!.second[sortOrder.ordinal].isChecked = true
    }

    private fun updateSections(
        sectionsList: List<ProductItem.Section>,
    ) {
        sectionsAdapter?.sections = sectionsList
        layout?.run {
            sectionIcon.isVisible = sectionsList.any { it !is ProductItem.Section.All }
            sectionLayout.setOnClickListener { showSections = isVisible && !showSections }
        }
    }

    private fun updateSection(section: ProductItem.Section) {
        layout?.sectionName?.text = when (section) {
            is ProductItem.Section.All -> getString(stringRes.all_applications)
            is ProductItem.Section.Category -> section.name
            is ProductItem.Section.Repository -> section.name
        }
        productFragments.filter { it.source.sections }.forEach { it.setSection(section) }
    }

    private fun animateSectionsList() {
        val sectionsList = sectionsList!!
        val value = if (sectionsList.visibility != View.VISIBLE) {
            0f
        } else {
            sectionsList.height.toFloat() / (sectionsList.parent as View).height
        }
        val target = if (showSections) 0.98f else 0f
        sectionsAnimator?.cancel()
        sectionsAnimator = null

        if (value != target) {
            sectionsAnimator = ValueAnimator.ofFloat(value, target).apply {
                duration = (250 * abs(target - value)).toLong()
                interpolator = DecelerateInterpolator(2f)
                addUpdateListener {
                    val newValue = animatedValue as Float
                    sectionsList.apply {
                        val height = ((parent as View).height * newValue).toInt()
                        val visible = height > 0
                        if (isVisible != visible) isVisible = visible
                        if (layoutParams.height != height) {
                            layoutParams.height = height
                            requestLayout()
                        }
                    }
                    if (target <= 0f && newValue <= 0f) {
                        sectionsAnimator = null
                    }
                }
                start()
            }
        }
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
            val source = AppListFragment.Source.entries[position]
            layout?.navigation?.menu?.findItem(source.titleResId)?.isChecked = true
            updateUpdateNotificationBlocker(source)
            sortOrderMenu!!.first.apply {
                setShowAsActionFlags(
                    if (resources.configuration.screenWidthDp >= 300) {
                        MenuItem.SHOW_AS_ACTION_ALWAYS
                    } else {
                        0
                    },
                )
            }
            if (showSections && !source.sections) {
                showSections = false
            }
        }

        override fun onPageScrollStateChanged(state: Int) {
            val source = AppListFragment.Source.entries[viewPager!!.currentItem]
            layout!!.sectionChange.isEnabled =
                state != ViewPager2.SCROLL_STATE_DRAGGING && source.sections
            if (state == ViewPager2.SCROLL_STATE_IDLE) {
                // onPageSelected can be called earlier than fragments created
                updateUpdateNotificationBlocker(source)
            }
        }
    }

    private class SectionsAdapter(
        private val onClick: (ProductItem.Section) -> Unit,
    ) : StableRecyclerAdapter<SectionsAdapter.ViewType, RecyclerView.ViewHolder>() {
        enum class ViewType { SECTION }

        private class SectionViewHolder(context: Context) :
            RecyclerView.ViewHolder(FrameLayout(context)) {
            val title: TextView = TextView(context)

            init {
                with(title) {
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(16.dp, 0, 16.dp, 0)
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        FrameLayout.LayoutParams.MATCH_PARENT,
                    )
                }
                with(itemView as FrameLayout) {
                    layoutParams = RecyclerView.LayoutParams(
                        RecyclerView.LayoutParams.MATCH_PARENT,
                        48.dp,
                    )
                    background = context.selectableBackground
                    addView(title)
                }
            }
        }

        var sections: List<ProductItem.Section> = emptyList()
            set(value) {
                field = value
                notifyDataSetChanged()
            }

        fun configureDivider(
            context: Context,
            position: Int,
            configuration: DividerConfiguration,
        ) {
            val currentSection = sections[position]
            val nextSection = sections.getOrNull(position + 1)
            when {
                nextSection != null && currentSection.javaClass != nextSection.javaClass -> {
                    val padding = context.resources.sizeScaled(16)
                    configuration.set(
                        needDivider = true,
                        toTop = false,
                        paddingStart = padding,
                        paddingEnd = padding,
                    )
                }

                else -> {
                    configuration.set(
                        needDivider = false,
                        toTop = false,
                        paddingStart = 0,
                        paddingEnd = 0,
                    )
                }
            }
        }

        override val viewTypeClass: Class<ViewType>
            get() = ViewType::class.java

        override fun getItemCount(): Int = sections.size
        override fun getItemDescriptor(position: Int): String = sections[position].toString()
        override fun getItemEnumViewType(position: Int): ViewType = ViewType.SECTION

        override fun onCreateViewHolder(
            parent: ViewGroup,
            viewType: ViewType,
        ): RecyclerView.ViewHolder {
            return SectionViewHolder(parent.context).apply {
                itemView.setOnClickListener { onClick(sections[absoluteAdapterPosition]) }
            }
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            holder as SectionViewHolder
            val section = sections[position]
            val previousSection = sections.getOrNull(position - 1)
            val nextSection = sections.getOrNull(position + 1)
            val margin = holder.itemView.resources.sizeScaled(8)
            val layoutParams = holder.itemView.layoutParams as RecyclerView.LayoutParams
            layoutParams.topMargin = if (previousSection == null ||
                section.javaClass != previousSection.javaClass
            ) {
                margin
            } else {
                0
            }
            layoutParams.bottomMargin = if (nextSection == null ||
                section.javaClass != nextSection.javaClass
            ) {
                margin
            } else {
                0
            }
            holder.title.text = when (section) {
                is ProductItem.Section.All -> holder.itemView.resources.getString(
                    stringRes.all_applications,
                )

                is ProductItem.Section.Category -> section.name
                is ProductItem.Section.Repository -> section.name
            }
        }
    }
}
