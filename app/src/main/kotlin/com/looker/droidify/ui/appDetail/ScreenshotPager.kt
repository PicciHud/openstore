package com.looker.droidify.ui.appDetail

import android.content.Context
import android.view.View
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.OrientationHelper
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.SnapHelper
import kotlin.math.abs
import kotlin.math.roundToInt

internal const val MAX_CELL_HEIGHT_DP = 220

/** Use the original portrait grid for the height and for previews still loading. */
class ScreenshotPageLayoutManager(
    context: Context,
    private val aspectRatio: (Int) -> Float = { 0f },
) : LinearLayoutManager(context, HORIZONTAL, false) {
    private val density = context.resources.displayMetrics.density
    private val space get() = width - paddingStart - paddingEnd
    private var margins = 0

    val perPage: Int
        get() = when {
            space / density < 360 -> 2
            space / density >= 600 -> 4
            else -> 3
        }

    private val portraitWidth get() = (space / perPage - margins).coerceAtLeast(1)
    private val previewHeight get() =
        (portraitWidth * 16f / 9f).roundToInt().coerceAtMost((MAX_CELL_HEIGHT_DP * density).roundToInt())

    private fun previewWidth(position: Int): Int {
        val ratio = aspectRatio(position)
        return if (ratio > 0) (previewHeight * ratio).roundToInt().coerceAtLeast(1) else portraitWidth
    }

    override fun measureChildWithMargins(child: View, widthUsed: Int, heightUsed: Int) {
        val lp = child.layoutParams as RecyclerView.LayoutParams
        margins = lp.marginStart + lp.marginEnd
        lp.height = previewHeight
        lp.width = previewWidth(getPosition(child))
        super.measureChildWithMargins(child, widthUsed, heightUsed)
    }

    internal data class Page(val position: Int, val inset: Int = 0)

    /** Pack complete previews, then align a partial final page with the trailing edge. */
    internal fun pages(): List<Page> {
        if (space <= 0 || itemCount == 0) return emptyList()
        val widths = IntArray(itemCount) { previewWidth(it) + margins }
        var last = itemCount
        var remaining = space
        while (last > 0 && widths[last - 1] <= remaining) {
            last--
            remaining -= widths[last]
        }
        if (last == 0) return listOf(Page(0))
        val pages = mutableListOf<Page>()
        var start = 0
        while (start < last) {
            pages.add(Page(start))
            var used = widths[start]
            start++
            while (start < last && widths[start] <= space - used) {
                used += widths[start]
                start++
            }
        }
        if (last < itemCount) pages.add(Page(last, remaining))
        return pages
    }
}

class ScreenshotPageSnapHelper : SnapHelper() {
    private fun RecyclerView.LayoutManager.isRtl() = layoutDirection == View.LAYOUT_DIRECTION_RTL

    private fun snapDistance(manager: RecyclerView.LayoutManager, view: View, inset: Int): Int {
        val helper = OrientationHelper.createHorizontalHelper(manager)
        return if (manager.isRtl()) {
            helper.getDecoratedEnd(view) - helper.endAfterPadding + inset
        } else {
            helper.getDecoratedStart(view) - helper.startAfterPadding - inset
        }
    }

    override fun calculateDistanceToFinalSnap(
        layoutManager: RecyclerView.LayoutManager,
        targetView: View,
    ): IntArray {
        val position = layoutManager.getPosition(targetView)
        val inset = (layoutManager as ScreenshotPageLayoutManager).pages()
            .firstOrNull { it.position == position }?.inset ?: 0
        return intArrayOf(snapDistance(layoutManager, targetView, inset), 0)
    }

    // Allow free panning inside a screenshot wider than the viewport.
    private fun canPan(manager: ScreenshotPageLayoutManager): Boolean {
        val helper = OrientationHelper.createHorizontalHelper(manager)
        for (index in 0 until manager.childCount) {
            val child = manager.getChildAt(index) ?: continue
            if (helper.getDecoratedMeasurement(child) > helper.totalSpace &&
                helper.getDecoratedStart(child) < helper.endAfterPadding &&
                helper.getDecoratedEnd(child) > helper.startAfterPadding
            ) return true
        }
        return false
    }

    override fun findSnapView(layoutManager: RecyclerView.LayoutManager): View? {
        val manager = layoutManager as? ScreenshotPageLayoutManager ?: return null
        if (canPan(manager)) return null
        var closest: View? = null
        var closestDistance = Int.MAX_VALUE
        for (page in manager.pages()) {
            val child = manager.findViewByPosition(page.position) ?: continue
            val distance = abs(snapDistance(manager, child, page.inset))
            if (distance < closestDistance) {
                closest = child
                closestDistance = distance
            }
        }
        return closest
    }

    override fun findTargetSnapPosition(
        layoutManager: RecyclerView.LayoutManager,
        velocityX: Int,
        velocityY: Int,
    ): Int {
        val manager = layoutManager as? ScreenshotPageLayoutManager ?: return RecyclerView.NO_POSITION
        val first = manager.findFirstVisibleItemPosition()
        if (first == RecyclerView.NO_POSITION || canPan(manager)) return RecyclerView.NO_POSITION
        val pages = manager.pages()
        val direction = if (manager.isRtl()) -1 else 1
        val forward = velocityX * direction > 0
        for (page in if (forward) pages else pages.asReversed()) {
            val child = manager.findViewByPosition(page.position)
            val delta = if (child == null) {
                page.position - first
            } else {
                snapDistance(manager, child, page.inset) * direction
            }
            if (delta != 0 && (delta > 0) == forward) return page.position
        }
        return RecyclerView.NO_POSITION
    }
}
