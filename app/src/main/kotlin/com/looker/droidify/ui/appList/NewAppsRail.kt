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
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.AnimationUtils
import android.widget.ImageView
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.LinearSmoothScroller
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
import com.looker.droidify.widget.CatalogColor
import com.looker.droidify.widget.catalogColor
import kotlin.math.abs
import kotlin.math.roundToInt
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

/** Duration of one automatic page turn; manual dragging and flinging keep their own timing. */
internal const val RAIL_AUTO_PAGE_MS = 900

/** Crossfade when the automatic cycle returns from the last page to the first. */
internal const val RAIL_RESET_MS = 500L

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

/** Only the cycle wrap uses a reset; normal automatic turns animate forward. */
internal fun isRailCycleReset(page: Int, target: Int): Boolean = target < page

/** Continuous adapter position, independent of which of the two nearest pages the snap helper picks. */
internal fun railScrollPosition(
    page: Int,
    startDistance: Int,
    stride: Int,
    rtl: Boolean,
    pageCount: Int,
): Float {
    if (pageCount <= 0) return 0f
    if (stride <= 0) return page.coerceIn(0, pageCount - 1).toFloat()
    val direction = if (rtl) 1f else -1f
    return (page + direction * startDistance.toFloat() / stride)
        .coerceIn(0f, (pageCount - 1).toFloat())
}

/** Automatic turns slow down over longer distances instead of jumping through several pages. */
internal fun railAutoScrollDuration(distance: Int, stride: Int): Int {
    if (distance <= 0 || stride <= 0) return 0
    return (distance.toFloat() * RAIL_AUTO_PAGE_MS / stride).roundToInt().coerceAtLeast(1)
}

internal class NewAppsRail(
    private val binding: ExploreHeaderBinding,
    private val scope: CoroutineScope,
    private val lifecycle: Lifecycle,
    open: (NewApp) -> Unit,
    seeAll: () -> Unit,
    private val onPage: (Int) -> Unit,
) {
    private val tones = LruCache<IconKey, Tones>(100)
    private val columns = Columns(scope, open, seeAll, tones)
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
    private var wrap: Runnable? = null

    init {
        binding.pages.apply {
            layoutManager = manager
            adapter = columns
            itemAnimator = null
            snap.attachToRecyclerView(this)
            onDragEnd = {
                cancelFadeReset()
                released = it && columns.hasEndPage
            }
            addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                    if (newState != RecyclerView.SCROLL_STATE_IDLE || !released) return
                    if (recyclerView.scrollState != RecyclerView.SCROLL_STATE_IDLE) return
                    released = false
                    val last = columns.itemCount - 1
                    if (!columns.hasEndPage || endProgress() < 0.99f) return
                    // Return to the last pair on Back. Never navigate on restoration or a data change.
                    showPage(last - 1)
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
                    if (page >= 0) {
                        updateDots(view, page)
                        selectPage(page)
                    }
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
                cancelFadeReset()
            }
        })
        if (binding.pages.isAttachedToWindow) startAutoAdvance()
    }

    /**
     * One page every [RAIL_INTERVAL], and never the arrow: the automatic advance shows the apps
     * only, so it can neither open the full list nor an app. A drag, a fling or a page that is not
     * on screen restarts the countdown, which leaves the whole pause to read the page. The wrap to
     * the first page crossfades directly between the two ends of the cycle.
     */
    private fun startAutoAdvance() {
        autoJob?.cancel()
        autoJob = scope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                var waited = 0L
                while (true) {
                    delay(RAIL_TICK)
                    if (wrap != null || !canAdvance() ||
                        binding.pages.scrollState != RecyclerView.SCROLL_STATE_IDLE
                    ) {
                        waited = 0
                        continue
                    }
                    waited += RAIL_TICK
                    if (waited < RAIL_INTERVAL) continue
                    waited = 0
                    val page = selectedPage
                    val target = nextAppPage(page, appPages())
                    if (target != page) {
                        // The cycle reset returns to the first page without rewinding through all the others.
                        if (isRailCycleReset(page, target)) {
                            fadeResetToPage(target)
                        } else {
                            smoothScrollToPage(target)
                        }
                    }
                }
            }
        }
    }

    /** A single automatic turn with a soft start and end, aligned by the same snap helper. */
    private fun smoothScrollToPage(target: Int) {
        val stride = pageStride()
        if (stride <= 0) return
        val scroller = object : LinearSmoothScroller(binding.pages.context) {
            private val interpolator = AccelerateDecelerateInterpolator()

            override fun calculateTimeForScrolling(dx: Int): Int =
                railAutoScrollDuration(abs(dx), stride)

            override fun calculateTimeForDeceleration(dx: Int): Int =
                railAutoScrollDuration(abs(dx), stride)

            override fun onTargetFound(
                targetView: View,
                state: RecyclerView.State,
                action: RecyclerView.SmoothScroller.Action,
            ) {
                val distances = snap.calculateDistanceToFinalSnap(manager, targetView)
                val distance = maxOf(abs(distances[0]), abs(distances[1]))
                val duration = calculateTimeForDeceleration(distance)
                if (duration > 0) {
                    action.update(distances[0], distances[1], duration, interpolator)
                }
            }
        }
        scroller.targetPosition = target
        manager.startSmoothScroll(scroller)
    }

    /** Move to the first real page behind the outgoing image, without scrolling via the arrow. */
    private fun fadeResetToPage(target: Int) {
        cancelFadeReset()
        val pages = binding.pages
        if (!pages.isLaidOut || pages.width == 0 || pages.hasPendingAdapterUpdates()) return
        val from = selectedPage
        released = false
        pages.captureLastPage()
        showPage(target)
        binding.dots.setWrapProgress(from, 0f)
        // Start the clock only after the first page has been laid out behind the old one.
        // Use the display frame clock, as for normal RecyclerView automatic turns.
        val frames = object : Runnable {
            var start = 0L

            override fun run() {
                if (wrap !== this) return
                val elapsed = AnimationUtils.currentAnimationTimeMillis() - start
                if (elapsed >= RAIL_RESET_MS) {
                    cancelFadeReset()
                    return
                }
                val time = elapsed.toFloat() / RAIL_RESET_MS
                val progress = time * time * (3f - 2f * time)
                pages.setWrapProgress(progress)
                binding.dots.setWrapProgress(from, progress)
                pages.postOnAnimation(this)
            }
        }
        wrap = frames
        pages.doOnPreDraw {
            if (wrap === frames) {
                frames.start = AnimationUtils.currentAnimationTimeMillis()
                pages.postOnAnimation(frames)
            }
        }
    }

    private fun cancelFadeReset() {
        val frames = wrap ?: return
        wrap = null
        binding.pages.removeCallbacks(frames)
        binding.pages.setWrapProgress(1f)
        binding.dots.setWrapProgress(0, 1f)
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

    private fun pageStride(): Int = binding.pages.width - binding.pages.paddingEnd

    private fun updateDots(view: View, page: Int) {
        binding.dots.setScrollPosition(
            railScrollPosition(
                page,
                startDistance(view),
                pageStride(),
                binding.pages.layoutDirection == View.LAYOUT_DIRECTION_RTL,
                columns.itemCount,
            ),
        )
    }

    /** Restores an exact page after a data change, before leaving the arrow, or during a fade reset. */
    private fun showPage(page: Int) {
        manager.scrollToPositionWithOffset(page, 0)
        binding.dots.setScrollPosition(page.toFloat())
        selectPage(page)
    }

    private fun endProgress(): Float {
        if (!columns.hasEndPage) return 0f
        val end = manager.findViewByPosition(columns.itemCount - 1) ?: return 0f
        val stride = pageStride()
        if (stride <= 0) return 0f
        return (1f - abs(startDistance(end)).toFloat() / stride).coerceIn(0f, 1f)
    }

    private fun selectPage(page: Int) {
        if (selectedPage == page) return
        selectedPage = page
        onPage(page)
        ViewCompat.setStateDescription(
            binding.pages,
            binding.root.context.getString(R.string.new_apps_page, page + 1, binding.dots.pageCount),
        )
    }

    fun bind(apps: List<NewApp>?, filtered: Boolean, page: Int) {
        cancelFadeReset()
        // A refresh or a filter change can move the end page underneath a settling swipe.
        released = false
        val pages = railColumns(apps.orEmpty())
        val visible = pages.isNotEmpty()
        binding.heading.orderName.setText(R.string.new_applications)
        binding.pages.isVisible = visible
        binding.noNewApps.isVisible = apps != null && apps.isEmpty()
        binding.noNewApps.setText(if (filtered) R.string.no_new_apps_filtered else R.string.no_new_apps)
        binding.dots.isVisible = visible && pages.size > 1
        if (binding.dots.pageCount != pages.size) {
            selectedPage = -1
            binding.dots.setPageCount(pages.size)
        }
        with(binding.pages) {
            val inset = if (pages.size > 1) 78.dp else 0
            if (paddingEnd != inset) setPaddingRelative(0, 0, inset, 0)
        }
        columns.submitList(pages) {
            if (pages.isNotEmpty()) {
                val target = page.coerceIn(pages.indices)
                showPage(target)
            }
        }
    }

    private class Columns(
        val scope: CoroutineScope,
        val open: (NewApp) -> Unit,
        val seeAll: () -> Unit,
        val tones: LruCache<IconKey, Tones>,
    ) : ListAdapter<RailColumn, Column>(Diff) {
        val hasEndPage: Boolean get() = itemCount > 1 && getItem(itemCount - 1).top == null

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Column(NewAppsColumnBinding.inflate(LayoutInflater.from(parent.context), parent, false), scope, tones)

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

    private class Column(binding: NewAppsColumnBinding, scope: CoroutineScope, tones: LruCache<IconKey, Tones>) :
        RecyclerView.ViewHolder(binding.root) {
        val gap = binding.rowGap
        val top = Tile(binding.topTile, scope, true, tones)
        val bottom = Tile(binding.bottomTile, scope, false, tones)
    }

    private class Tile(
        val binding: NewAppTileBinding,
        val scope: CoroutineScope,
        val upperTile: Boolean,
        val tones: LruCache<IconKey, Tones>,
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

internal data class Tones(val light: Int, val dark: Int)

/** Keep a muted field visible in light mode. The same pair swaps roles in dark mode. */
internal fun tileTones(source: CatalogColor) = Tones(
    ColorUtils.blendARGB(source.color, Color.WHITE, if (source.mutedField) 0.55f else 0.75f),
    ColorUtils.blendARGB(source.color, Color.BLACK, 0.75f),
)
