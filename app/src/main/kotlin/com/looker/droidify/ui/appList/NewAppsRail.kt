package com.looker.droidify.ui.appList

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.LruCache
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView
import coil3.dispose
import com.google.android.material.color.MaterialColors
import com.looker.droidify.R
import com.looker.droidify.databinding.ExploreHeaderBinding
import com.looker.droidify.databinding.NewAppTileBinding
import com.looker.droidify.databinding.NewAppsColumnBinding
import com.looker.droidify.utility.common.extension.dp
import com.looker.droidify.utility.common.extension.isLightTheme
import com.looker.droidify.utility.common.extension.loadAppIcon
import com.looker.droidify.utility.common.extension.performTickFeedback
import com.looker.droidify.widget.catalogColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.google.android.material.R as MaterialR

internal const val RAIL_LIMIT = 10

/** The carousel shows one page at a time and moves on by itself after this pause. */
internal const val RAIL_INTERVAL = 5_000L

/** How often the timer looks at the page: the countdown restarts while a gesture is running. */
private const val RAIL_TICK = 250L

internal data class RailColumn(val top: NewApp?, val bottom: NewApp?)

/**
 * The last slot opens the full list: the column after the last pair, or the slot under a single
 * app when the count is odd, which onBindViewHolder fills with the arrow.
 */
internal fun railColumns(apps: List<NewApp>): List<RailColumn> =
    if (apps.isEmpty()) emptyList() else (0..apps.size step 2).map { index ->
        RailColumn(apps.getOrNull(index), apps.getOrNull(index + 1))
    }

/** The pages that hold apps: the column of the arrow, when it has one, is not one of them. */
internal fun appPageCount(columns: Int, hasEndPage: Boolean): Int =
    if (hasEndPage) columns - 1 else columns

/** The page shown after this one: one at a time, and back to the first after the last app. */
internal fun nextAppPage(page: Int, appPages: Int): Int {
    if (appPages <= 1) return 0
    return (page.coerceIn(0, appPages - 1) + 1) % appPages
}

internal class NewAppsRail(
    private val binding: ExploreHeaderBinding,
    private val scope: CoroutineScope,
    private val lifecycle: Lifecycle,
    open: (NewApp) -> Unit,
    seeAll: () -> Unit,
    private val onPage: (Int) -> Unit,
) {
    private val columns = Columns(scope, open, seeAll)
    private val manager = object : LinearLayoutManager(binding.root.context, RecyclerView.HORIZONTAL, false) {
        override fun measureChildWithMargins(child: View, widthUsed: Int, heightUsed: Int) {
            // The final column has no next preview. Reclaim its inset while preserving
            // the decorated stride used by the snap helper, including after a filter change.
            val last = getPosition(child) == itemCount - 1
            val params = child.layoutParams as RecyclerView.LayoutParams
            params.leftMargin = if (last) -paddingLeft else 0
            params.rightMargin = if (last) -paddingRight else 0
            with(child) {
                setPaddingRelative(0, 0, if (last) 0 else 4.dp, 0)
            }
            super.measureChildWithMargins(child, widthUsed, heightUsed)
        }
    }
    private val snap = object : PagerSnapHelper() {
        override fun calculateDistanceToFinalSnap(
            layoutManager: RecyclerView.LayoutManager,
            targetView: View,
        ): IntArray = intArrayOf(startDistance(targetView), 0)
    }

    private fun startDistance(view: View): Int =
        if (binding.pages.layoutDirection == View.LAYOUT_DIRECTION_RTL) {
            view.right - binding.pages.width
        } else {
            view.left
        }

    private var selectedPage = -1
    private var released = false
    private val onScreen = Rect()
    private var autoJob: Job? = null

    init {
        binding.pages.apply {
            layoutManager = manager
            adapter = columns
            itemAnimator = null
            snap.attachToRecyclerView(this)
            onDragEnd = { released = it && columns.hasEndPage }
            addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                    if (newState != RecyclerView.SCROLL_STATE_IDLE || !released) return
                    if (recyclerView.scrollState != RecyclerView.SCROLL_STATE_IDLE) return
                    released = false
                    val last = columns.itemCount - 1
                    if (!columns.hasEndPage || endProgress() < 0.99f) return
                    // Return to the last pair on Back. Never navigate on restoration or a data change.
                    manager.scrollToPositionWithOffset(last - 1, 0)
                    selectPage(last - 1)
                    // One tick for this activation, like the tap on the arrow.
                    binding.pages.performTickFeedback()
                    seeAll()
                }

                override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                    val progress = endProgress()
                    if (columns.hasEndPage) {
                        val holder = recyclerView.findViewHolderForAdapterPosition(columns.itemCount - 1) as? Column
                        holder?.top?.binding?.icon?.apply {
                            scaleX = 1f + progress * 0.65f
                            scaleY = scaleX
                        }
                    }
                    val view = snap.findSnapView(manager) ?: return
                    val page = manager.getPosition(view)
                    if (page >= 0) selectPage(page)
                }
            })
        }
        binding.pages.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) {
                startAutoAdvance()
            }

            override fun onViewDetachedFromWindow(view: View) {
                // A recycled header stops its timer instead of holding the old view.
                autoJob?.cancel()
                autoJob = null
            }
        })
        if (binding.pages.isAttachedToWindow) startAutoAdvance()
    }

    /**
     * One page every [RAIL_INTERVAL], and never the arrow: the automatic advance shows the apps
     * only, so it can neither open the full list nor an app. A drag, a fling or a page that is not
     * on screen restarts the countdown, which leaves the whole pause to read the page.
     */
    private fun startAutoAdvance() {
        autoJob?.cancel()
        autoJob = scope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                var waited = 0L
                while (true) {
                    delay(RAIL_TICK)
                    if (!canAdvance() || binding.pages.scrollState != RecyclerView.SCROLL_STATE_IDLE) {
                        waited = 0
                        continue
                    }
                    waited += RAIL_TICK
                    if (waited < RAIL_INTERVAL) continue
                    waited = 0
                    val page = selectedPage
                    val target = nextAppPage(page, appPages())
                    if (target != page) binding.pages.smoothScrollToPosition(target)
                }
            }
        }
    }

    private fun appPages(): Int = appPageCount(columns.itemCount, columns.hasEndPage)

    /** The rail advances only while it is on screen and holds at least two pages of apps. */
    private fun canAdvance(): Boolean = with(binding.pages) {
        val page = selectedPage
        // The page of the arrow belongs to the user: the timer waits there instead of moving on.
        if (appPages() < 2 || page !in 0 until appPages()) return@with false
        if (!isShown || windowVisibility != View.VISIBLE || height == 0) return@with false
        // The full list covers the tabs without detaching them, and Explore scrolls the rail away.
        getLocalVisibleRect(onScreen) && onScreen.height() * 2 >= height
    }

    private fun endProgress(): Float {
        if (!columns.hasEndPage) return 0f
        val end = manager.findViewByPosition(columns.itemCount - 1) ?: return 0f
        val stride = binding.pages.width - binding.pages.paddingEnd
        if (stride <= 0) return 0f
        return (1f - kotlin.math.abs(startDistance(end)).toFloat() / stride).coerceIn(0f, 1f)
    }

    private fun selectPage(page: Int) {
        if (selectedPage == page) return
        selectedPage = page
        onPage(page)
        ViewCompat.setStateDescription(
            binding.pages,
            binding.root.context.getString(R.string.new_apps_page, page + 1, binding.dots.childCount),
        )
        with(binding.dots) {
            for (i in 0 until childCount) getChildAt(i).alpha = if (i == page) 1f else 0.32f
        }
    }

    fun bind(apps: List<NewApp>?, filtered: Boolean, searching: Boolean, page: Int) {
        // A refresh or a filter change can move the end page underneath a settling swipe.
        released = false
        val pages = railColumns(apps.orEmpty())
        val visible = !searching && pages.isNotEmpty()
        binding.heading.orderName.setText(
            if (searching) R.string.recently_updated else R.string.new_applications,
        )
        binding.recent.isVisible = !searching
        binding.pages.isVisible = visible
        binding.noNewApps.isVisible = !searching && apps != null && apps.isEmpty()
        binding.noNewApps.setText(if (filtered) R.string.no_new_apps_filtered else R.string.no_new_apps)
        with(binding.dots) {
            isVisible = visible && pages.size > 1
            if (childCount != pages.size) {
                selectedPage = -1
                removeAllViews()
                repeat(pages.size) {
                    val dot = View(context)
                    dot.background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(MaterialColors.getColor(dot, androidx.appcompat.R.attr.colorPrimary))
                    }
                    addView(dot, android.widget.LinearLayout.LayoutParams(6.dp, 6.dp).apply {
                        marginStart = 3.dp
                        marginEnd = 3.dp
                    })
                }
            }
        }
        with(binding.pages) {
            val inset = if (pages.size > 1) 78.dp else 0
            if (paddingEnd != inset) setPaddingRelative(0, 0, inset, 0)
        }
        columns.submitList(pages) {
            if (pages.isNotEmpty() && !searching) {
                val target = page.coerceIn(pages.indices)
                manager.scrollToPositionWithOffset(target, 0)
                selectPage(target)
            }
        }
    }

    private class Columns(
        val scope: CoroutineScope,
        val open: (NewApp) -> Unit,
        val seeAll: () -> Unit,
    ) : ListAdapter<RailColumn, Column>(Diff) {
        val hasEndPage: Boolean get() = itemCount > 1 && getItem(itemCount - 1).top == null

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Column(NewAppsColumnBinding.inflate(LayoutInflater.from(parent.context), parent, false), scope)

        override fun onBindViewHolder(holder: Column, position: Int) {
            val column = getItem(position)
            holder.top.bind(column.top, open, seeAll, single = column.top == null)
            holder.gap.isVisible = column.top != null
            holder.bottom.binding.root.isVisible = column.top != null
            if (column.top != null) holder.bottom.bind(column.bottom, open, seeAll) else holder.bottom.clear()
        }

        override fun onViewRecycled(holder: Column) {
            holder.top.clear()
            holder.bottom.clear()
        }
    }

    private object Diff : DiffUtil.ItemCallback<RailColumn>() {
        override fun areItemsTheSame(oldItem: RailColumn, newItem: RailColumn) =
            oldItem.top?.item?.packageName == newItem.top?.item?.packageName

        override fun areContentsTheSame(oldItem: RailColumn, newItem: RailColumn) =
            oldItem.top.sameRow(newItem.top) && oldItem.bottom.sameRow(newItem.bottom)
    }

    private class Column(binding: NewAppsColumnBinding, scope: CoroutineScope) :
        RecyclerView.ViewHolder(binding.root) {
        val gap = binding.rowGap
        val top = Tile(binding.topTile, scope, true)
        val bottom = Tile(binding.bottomTile, scope, false)
    }

    private class Tile(
        val binding: NewAppTileBinding,
        val scope: CoroutineScope,
        val upperTile: Boolean,
    ) {
        private val shape = GradientDrawable()
        private val light = binding.root.context.isLightTheme
        private var job: Job? = null
        private var current: NewApp? = null

        init {
            val ripple = MaterialColors.getColor(binding.root, android.R.attr.colorControlHighlight)
            binding.root.background = RippleDrawable(ColorStateList.valueOf(ripple), shape, null)
            binding.icon.shapeAppearanceModel = binding.icon.shapeAppearanceModel.withCornerSize(
                14f * binding.root.resources.displayMetrics.density,
            )
        }

        fun clear() {
            current = null
            job?.cancel()
            binding.icon.dispose()
        }

        fun bind(app: NewApp?, open: (NewApp) -> Unit, seeAll: () -> Unit, single: Boolean = false) {
            clear()
            current = app
            with(binding.root) {
                val a = (if (upperTile) 20.dp else 6.dp).toFloat()
                val b = (if (!upperTile || single) 20.dp else 6.dp).toFloat()
                shape.cornerRadii = floatArrayOf(a, a, a, a, b, b, b, b)
                val row = maxOf(78.dp, binding.name.lineHeight + binding.summary.lineHeight + 16.dp)
                updateLayoutParams { height = if (single) row * 2 + 4.dp else row }
                setOnClickListener { tile ->
                    if (app == null) {
                        // One tick for this activation; the tiles of the apps give none.
                        tile.performTickFeedback()
                        seeAll()
                    } else {
                        open(app)
                    }
                }
            }
            binding.summary.isVisible = !app?.item?.summary.isNullOrBlank()
            binding.icon.scaleX = 1f
            binding.icon.scaleY = 1f
            binding.icon.scaleType = if (app == null) ImageView.ScaleType.CENTER else ImageView.ScaleType.FIT_CENTER
            if (app == null) {
                binding.name.setText(R.string.see_all)
                binding.root.contentDescription = binding.name.text
                binding.icon.setImageResource(R.drawable.ic_see_all)
                themeColors()
                return
            }
            val item = app.item
            binding.name.text = item.name
            binding.summary.text = item.summary
            binding.root.contentDescription =
                listOf(item.name, item.summary).filter { it.isNotBlank() }.joinToString()
            val key = IconKey(item.packageName, item.version, item.icon(binding.icon, app.repository))
            val cached = tones.get(key)
            if (cached != null) {
                paint(cached)
            } else {
                paint(color(MaterialR.attr.colorSurfaceContainerHigh), color(MaterialR.attr.colorOnSurface))
            }
            binding.icon.loadAppIcon(item, app.repository) { bitmap ->
                if (current !== app) return@loadAppIcon
                if (bitmap == null) {
                    themeColors()
                } else if (cached == null) {
                    job?.cancel()
                    job = scope.launch {
                        val result = withContext(Dispatchers.Default) { tileTones(bitmap.catalogColor()) }
                        tones.put(key, result)
                        paint(result)
                    }
                }
            }
        }

        private fun color(attr: Int) = MaterialColors.getColor(binding.root, attr)

        private fun themeColors() {
            paint(color(MaterialR.attr.colorPrimaryContainer), color(MaterialR.attr.colorOnPrimaryContainer))
        }

        private fun paint(colors: Tones) {
            if (light) paint(colors.light, colors.dark) else paint(colors.dark, colors.light)
        }

        private fun paint(container: Int, ink: Int) {
            shape.setColor(container)
            binding.name.setTextColor(ink)
            binding.summary.setTextColor(ink)
        }
    }
}

private data class IconKey(val pkg: String, val version: String, val url: String?)
private val tones = LruCache<IconKey, Tones>(100)

internal data class Tones(val light: Int, val dark: Int)

/** Even the darkest light tone (#bfbfbf) against the lightest dark tone (#3f3f3f) meets AA. */
internal fun tileTones(color: Int) = Tones(
    ColorUtils.blendARGB(color, Color.WHITE, 0.75f),
    ColorUtils.blendARGB(color, Color.BLACK, 0.75f),
)
