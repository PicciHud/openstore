package com.looker.droidify.ui.appDetail

import android.content.Context
import android.view.View
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.OrientationHelper
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.SnapHelper
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Horizontal list of the screenshots of the app details, shown a page at a time: every cell is
 * one page width divided by [perPage], and its height follows a phone screen (16:9) up to
 * [MAX_CELL_HEIGHT_DP]. Fewer items than a page keep the same cell size from the start.
 */
class ScreenshotPageLayoutManager(context: Context) :
    LinearLayoutManager(context, HORIZONTAL, false) {

    private val density = context.resources.displayMetrics.density

    /** Cells per page: 2 below 360dp of width, 4 from 600dp (landscape, tablets), 3 between. */
    var perPage = 3
        private set

    override fun checkLayoutParams(lp: RecyclerView.LayoutParams): Boolean {
        val space = width - paddingStart - paddingEnd
        if (space <= 0) return true
        val widthDp = space / density
        perPage = when {
            widthDp < 360 -> 2
            widthDp >= 600 -> 4
            else -> 3
        }
        val cellWidth = space / perPage - lp.marginStart - lp.marginEnd
        lp.width = cellWidth
        lp.height = (cellWidth * 16f / 9f).roundToInt().coerceAtMost((MAX_CELL_HEIGHT_DP * density).roundToInt())
        return true
    }

    private companion object {
        const val MAX_CELL_HEIGHT_DP = 220
    }
}

/**
 * Snaps the screenshots to the start of a page: a fling moves one page forward or back, a drag
 * settles on the nearest page start. The last page, when shorter, ends at the end of the list.
 */
class ScreenshotPageSnapHelper : SnapHelper() {

    private fun RecyclerView.LayoutManager.isRtl(): Boolean =
        layoutDirection == View.LAYOUT_DIRECTION_RTL

    private fun perPage(layoutManager: RecyclerView.LayoutManager): Int =
        (layoutManager as? ScreenshotPageLayoutManager)?.perPage ?: 1

    // A short final page overlaps the preceding page. With four images and three slots,
    // the two reachable starts are positions 0 and 1, not 0 and 3.
    private fun lastStart(layoutManager: RecyclerView.LayoutManager): Int =
        (layoutManager.itemCount - perPage(layoutManager)).coerceAtLeast(0)

    private fun snapDistance(layoutManager: RecyclerView.LayoutManager, view: View): Int {
        val helper = OrientationHelper.createHorizontalHelper(layoutManager)
        val last = lastStart(layoutManager)
        // Cell widths are rounded down. Leave the spare pixels at the leading edge
        // on the final page so its last image aligns exactly with the trailing edge.
        val inset = if (last > 0 && layoutManager.getPosition(view) == last) {
            helper.totalSpace - perPage(layoutManager) * helper.getDecoratedMeasurement(view)
        } else 0
        return if (layoutManager.isRtl()) {
            helper.getDecoratedEnd(view) - helper.endAfterPadding + inset
        } else {
            helper.getDecoratedStart(view) - helper.startAfterPadding - inset
        }
    }

    override fun calculateDistanceToFinalSnap(
        layoutManager: RecyclerView.LayoutManager,
        targetView: View,
    ): IntArray = intArrayOf(snapDistance(layoutManager, targetView), 0)

    override fun findSnapView(layoutManager: RecyclerView.LayoutManager): View? {
        val perPage = perPage(layoutManager)
        val last = lastStart(layoutManager)
        var closest: View? = null
        var closestDistance = Int.MAX_VALUE
        for (index in 0 until layoutManager.childCount) {
            val child = layoutManager.getChildAt(index) ?: continue
            val position = layoutManager.getPosition(child)
            if (position !in 0..last || (position != last && position % perPage != 0)) continue
            val distance = abs(snapDistance(layoutManager, child))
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
        val linear = layoutManager as? LinearLayoutManager ?: return RecyclerView.NO_POSITION
        val first = linear.findFirstVisibleItemPosition()
        if (first == RecyclerView.NO_POSITION) return RecyclerView.NO_POSITION
        val perPage = perPage(layoutManager)
        val forward = if (layoutManager.isRtl()) velocityX < 0 else velocityX > 0
        val last = lastStart(layoutManager)
        val start = first - first % perPage
        if (forward) return (start + perPage).coerceAtMost(last)
        val child = linear.findViewByPosition(first)
        return if (first == start && child != null && snapDistance(linear, child) == 0) {
            (start - perPage).coerceAtLeast(0)
        } else {
            start.coerceAtMost(last)
        }
    }
}
