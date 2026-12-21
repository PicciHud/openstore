package com.looker.droidify.widget

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.core.view.isEmpty
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.looker.droidify.utility.common.extension.dp
import com.looker.droidify.utility.common.extension.performTickFeedback
import com.looker.droidify.utility.common.extension.scrollbarThumb
import com.looker.droidify.utility.common.extension.scrollbarTrack
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The fast scrolling starts only on the handle itself. A touch anywhere else on the last strip
 * of the list, also at the height of a far position, keeps the normal scrolling: the back
 * gesture starts from the edge, and a tap must not jump the list.
 */
internal fun startsOnHandle(
    x: Float,
    y: Float,
    width: Int,
    trackWidth: Int,
    thumbHeight: Int,
    thumbTop: Int,
    rtl: Boolean,
): Boolean {
    val onTrack = if (rtl) x <= trackWidth else x >= width - trackWidth
    return onTrack && y >= thumbTop && y <= thumbTop + thumbHeight
}

/** Item-based geometry frozen for one visible session, including headers of different heights. */
internal data class FastScrollGeometry(
    val itemCount: Int,
    val visibleItems: Int,
    val viewportHeight: Int,
    val rowHeight: Int,
    val thumbHeight: Int,
)

internal data class FastScrollTarget(val position: Int, val offset: Int)

internal fun fastScrollGeometry(
    viewportHeight: Int,
    itemCount: Int,
    visibleItems: Int,
    minThumbHeight: Int,
): FastScrollGeometry? {
    if (viewportHeight <= 0 || visibleItems <= 0 || itemCount <= visibleItems) {
        return null
    }
    val rowHeight = (viewportHeight / visibleItems).coerceAtLeast(1)
    val proportionalHeight = (viewportHeight.toLong() * visibleItems / itemCount).toInt()
    val thumbHeight = max(proportionalHeight, minThumbHeight).coerceIn(1, viewportHeight)
    return FastScrollGeometry(itemCount, visibleItems, viewportHeight, rowHeight, thumbHeight)
}

internal fun canFastScroll(hasApps: Boolean, itemCount: Int, visibleItems: Int): Boolean =
    hasApps && visibleItems > 0 && itemCount > visibleItems

internal fun scrollFraction(offsetItems: Float, geometry: FastScrollGeometry): Float =
    (offsetItems / (geometry.itemCount - geometry.visibleItems)).coerceIn(0f, 1f)

/** Maps the handle fraction to an adapter position and a small offset inside that row. */
internal fun scrollTarget(targetOffset: Float, geometry: FastScrollGeometry): FastScrollTarget {
    val exactPosition = targetOffset.coerceIn(0f, 1f) *
        (geometry.itemCount - geometry.visibleItems)
    val position = exactPosition.toInt()
    val offset = -((exactPosition - position) * geometry.rowHeight).roundToInt()
    return FastScrollTarget(position, offset)
}

internal fun interpolatedThumbWidth(normalWidth: Int, pressedWidth: Int, fraction: Float): Int =
    (normalWidth + (pressedWidth - normalWidth) * fraction.coerceIn(0f, 1f)).roundToInt()

@SuppressLint("ClickableViewAccessibility")
class RecyclerFastScroller(
    private val recyclerView: RecyclerView,
    private val onScrollDirection: (scrollingDown: Boolean) -> Unit,
    private val hasApps: () -> Boolean,
) {
    companion object {
        private const val TRANSITION_IN = 100L
        private const val TRANSITION_OUT = 200L
        private const val TRANSITION_OUT_DELAY = 1000L
        private const val RELEASE_TRANSITION = 150L

        private val stateNormal = intArrayOf()
        private val statePressed = intArrayOf(android.R.attr.state_pressed)
    }

    private val normalThumbDrawable = recyclerView.context.scrollbarThumb.mutate().apply {
        state = stateNormal
    }
    private val pressedThumbDrawable = recyclerView.context.scrollbarThumb.mutate().apply {
        state = statePressed
    }
    private val trackDrawable = recyclerView.context.scrollbarTrack.mutate().apply {
        state = stateNormal
    }
    private val normalThumbWidth = normalThumbDrawable.intrinsicWidth.coerceAtLeast(1)
    private val pressedThumbWidth = pressedThumbDrawable.intrinsicWidth.coerceAtLeast(1)
    private val maxThumbWidth = max(normalThumbWidth, pressedThumbWidth)
    private val minThumbHeight = max(
        normalThumbDrawable.intrinsicHeight,
        pressedThumbDrawable.intrinsicHeight,
    ).coerceAtLeast(1)
    private val minTrackSize = with(recyclerView) { 16.dp }

    private data class FastScrolling(
        val geometry: FastScrollGeometry,
        val startAtThumbOffset: Float?,
        val startY: Float,
        val currentY: Float,
    )

    private var scrolling = false
    private var fastScrolling: FastScrolling? = null
    private var display = Pair(0L, false)
    private var geometry: FastScrollGeometry? = null
    private var pressedFraction = 0f
    private var pressTarget = 0f
    private var pressAnimator: ValueAnimator? = null

    private val invalidateTransition = Runnable(recyclerView::invalidate)

    private fun visibleItemCount(layoutManager: LinearLayoutManager): Int? {
        val first = layoutManager.findFirstVisibleItemPosition()
        val last = layoutManager.findLastVisibleItemPosition()
        if (first == RecyclerView.NO_POSITION || last == RecyclerView.NO_POSITION) return null
        return last - first + 1
    }

    private fun hasScrollableContent(): Boolean {
        val apps = hasApps()
        if (!apps) return false
        val itemCount = recyclerView.adapter?.itemCount ?: 0
        if (itemCount == 0) return false
        val layoutManager = recyclerView.layoutManager as? LinearLayoutManager ?: return false
        // Positions can be temporarily unknown during a layout: keep the current frame until the next one.
        val visibleItems = visibleItemCount(layoutManager) ?: return true
        return canFastScroll(apps, itemCount, visibleItems)
    }

    private fun scrollGeometry(): FastScrollGeometry? {
        if (!hasApps()) return null
        val layoutManager = recyclerView.layoutManager as? LinearLayoutManager ?: return null
        val itemCount = recyclerView.adapter?.itemCount ?: 0
        if (itemCount == 0 || recyclerView.isEmpty()) return null
        val visibleItems = visibleItemCount(layoutManager) ?: return null
        return fastScrollGeometry(
            recyclerView.height,
            itemCount,
            visibleItems,
            minThumbHeight,
        )
    }

    /** Empties or short lists must not keep a stale handle from the previous content. */
    private fun hideFastScroller() {
        val wasVisible = scrolling || fastScrolling != null || display.second || geometry != null
        val wasFastScrolling = fastScrolling != null
        val animator = pressAnimator
        pressAnimator = null
        animator?.cancel()
        recyclerView.removeCallbacks(invalidateTransition)
        scrolling = false
        fastScrolling = null
        geometry = null
        display = Pair(0L, false)
        pressedFraction = 0f
        pressTarget = 0f
        if (wasFastScrolling) {
            (recyclerView.parent as? ViewGroup)?.requestDisallowInterceptTouchEvent(false)
        }
        if (wasVisible) recyclerView.invalidate()
    }

    private fun currentOffset(geometry: FastScrollGeometry): Float {
        val layoutManager = recyclerView.layoutManager as? LinearLayoutManager ?: return 0f
        val position = layoutManager.findFirstVisibleItemPosition()
        if (position == RecyclerView.NO_POSITION) return 0f
        val view = layoutManager.findViewByPosition(position)
        val rowFraction = if (view != null && view.height > 0) {
            (-view.top.toFloat() / view.height).coerceIn(0f, 1f)
        } else {
            0f
        }
        return scrollFraction(position.toFloat() + rowFraction, geometry)
    }

    private fun calculateOffset(
        geometry: FastScrollGeometry,
        fastScrolling: FastScrolling,
    ): Float {
        val travel = (geometry.viewportHeight - geometry.thumbHeight).coerceAtLeast(1)
        return if (fastScrolling.startAtThumbOffset != null) {
            (fastScrolling.startAtThumbOffset +
                (fastScrolling.currentY - fastScrolling.startY) / travel).coerceIn(0f, 1f)
        } else {
            ((fastScrolling.currentY - geometry.thumbHeight / 2f) / travel).coerceIn(0f, 1f)
        }
    }

    /** Direct adapter scrolling avoids nested parents and long pixel-scroll layout chains. */
    private fun scroll(fastScrolling: FastScrolling) {
        val geometry = fastScrolling.geometry
        val target = scrollTarget(calculateOffset(geometry, fastScrolling), geometry)
        val layoutManager = recyclerView.layoutManager as? LinearLayoutManager ?: return
        layoutManager.scrollToPositionWithOffset(target.position, target.offset)
    }

    private fun setPressed(pressed: Boolean) {
        val target = if (pressed) 1f else 0f
        if (pressTarget == target) return
        pressTarget = target
        val start = pressedFraction
        val previous = pressAnimator
        pressAnimator = null
        previous?.cancel()
        if (pressed) {
            // The pressed shape stays fixed for the whole drag; only the release is animated.
            pressedFraction = target
            recyclerView.invalidate()
            return
        }
        val animator = ValueAnimator.ofFloat(start, target)
        pressAnimator = animator
        animator.duration = (RELEASE_TRANSITION * abs(target - start)).toLong().coerceAtLeast(1L)
        animator.interpolator = AccelerateDecelerateInterpolator()
        animator.addUpdateListener { animation ->
            pressedFraction = animation.animatedValue as Float
            recyclerView.invalidate()
        }
        animator.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                if (pressAnimator !== animation) return
                pressAnimator = null
                pressedFraction = target
                recyclerView.invalidate()
            }
        })
        animator.start()
    }

    private fun updateState(scrolling: Boolean, fastScrolling: FastScrolling?) {
        val oldDisplay = this.scrolling || this.fastScrolling != null
        val newDisplay = scrolling || fastScrolling != null
        val wasFastScrolling = this.fastScrolling != null
        val isFastScrolling = fastScrolling != null
        this.scrolling = scrolling
        this.fastScrolling = fastScrolling
        if (wasFastScrolling != isFastScrolling) setPressed(isFastScrolling)
        if (oldDisplay != newDisplay) {
            if (newDisplay) geometry = fastScrolling?.geometry ?: scrollGeometry()
            recyclerView.removeCallbacks(invalidateTransition)
            val time = SystemClock.elapsedRealtime()
            val passed = time - display.first
            val start = if (newDisplay && passed < (TRANSITION_OUT + TRANSITION_OUT_DELAY)) {
                if (passed <= TRANSITION_OUT_DELAY) {
                    0L
                } else {
                    time - ((TRANSITION_OUT_DELAY + TRANSITION_OUT - passed).toFloat() /
                        TRANSITION_OUT * TRANSITION_IN).toLong()
                }
            } else if (!newDisplay && passed < TRANSITION_IN) {
                time - ((TRANSITION_IN - passed).toFloat() / TRANSITION_IN *
                    TRANSITION_OUT).toLong() - TRANSITION_OUT_DELAY
            } else {
                if (!newDisplay) {
                    recyclerView.postDelayed(invalidateTransition, TRANSITION_OUT_DELAY)
                }
                time
            }
            display = Pair(start, newDisplay)
            recyclerView.invalidate()
        }
    }

    private val scrollListener = object : RecyclerView.OnScrollListener() {
        override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
            updateState(newState != RecyclerView.SCROLL_STATE_IDLE, fastScrolling)
        }

        override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
            if (fastScrolling == null) {
                recyclerView.invalidate()
            }
        }
    }

    private val touchListener = object : RecyclerView.OnItemTouchListener {
        private var disallowIntercept = false
        private var handledDownTime = -1L

        /** Begins the fast scrolling only when the touch lands on the handle. */
        private fun startFastScrolling(event: MotionEvent): Boolean {
            // The same DOWN reaches both onInterceptTouchEvent and onTouchEvent.
            if (event.downTime == handledDownTime) return false
            handledDownTime = event.downTime
            val rtl = recyclerView.layoutDirection == RecyclerView.LAYOUT_DIRECTION_RTL
            val trackWidth = maxOf(
                minTrackSize,
                normalThumbWidth,
                pressedThumbWidth,
                trackDrawable.intrinsicWidth,
            )
            val geometry = scrollGeometry() ?: return false
            val offset = currentOffset(geometry)
            val thumbTop = ((recyclerView.height - geometry.thumbHeight).coerceAtLeast(0) *
                offset).roundToInt()
            if (!startsOnHandle(
                    event.x,
                    event.y,
                    recyclerView.width,
                    trackWidth,
                    geometry.thumbHeight,
                    thumbTop,
                    rtl,
                )
            ) {
                return false
            }
            this@RecyclerFastScroller.geometry = geometry
            (recyclerView.parent as? ViewGroup)?.requestDisallowInterceptTouchEvent(true)
            // One tick for the press, through the touch feedback setting of the system.
            recyclerView.performTickFeedback()
            updateState(scrolling, FastScrolling(geometry, offset, event.y, event.y))
            recyclerView.invalidate()
            return true
        }

        private fun dragFastScrolling(event: MotionEvent, dragging: FastScrolling): Boolean {
            if (!hasScrollableContent()) {
                hideFastScroller()
                return true
            }
            val fastScrolling = dragging.copy(currentY = event.y)
            scroll(fastScrolling)
            if (event.actionMasked == MotionEvent.ACTION_MOVE) {
                val previous = calculateOffset(dragging.geometry, dragging)
                val current = calculateOffset(fastScrolling.geometry, fastScrolling)
                if (current != previous) onScrollDirection(current > previous)
            }
            updateState(scrolling, fastScrolling)
            recyclerView.invalidate()
            val released = event.actionMasked == MotionEvent.ACTION_UP ||
                event.actionMasked == MotionEvent.ACTION_CANCEL
            if (released) endFastScrolling()
            return true
        }

        /** Puts the handle back to its normal look, also when the gesture is cancelled. */
        private fun endFastScrolling() {
            (recyclerView.parent as? ViewGroup)?.requestDisallowInterceptTouchEvent(false)
            updateState(scrolling, null)
            recyclerView.invalidate()
        }

        private fun handleTouchEvent(event: MotionEvent, intercept: Boolean): Boolean {
            val dragging = fastScrolling
            return when {
                intercept && disallowIntercept -> false
                event.actionMasked == MotionEvent.ACTION_DOWN -> startFastScrolling(event)
                dragging == null -> false
                else -> dragFastScrolling(event, dragging)
            }
        }

        override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
            return handleTouchEvent(e, true)
        }

        override fun onTouchEvent(rv: RecyclerView, e: MotionEvent) {
            handleTouchEvent(e, false)
        }

        override fun onRequestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {
            this.disallowIntercept = disallowIntercept
            if (disallowIntercept && fastScrolling != null) {
                endFastScrolling()
            }
        }
    }

    private fun setThumbBounds(
        drawable: Drawable,
        width: Int,
        top: Int,
        height: Int,
        translateX: Int,
        rtl: Boolean,
    ) {
        if (rtl) {
            drawable.setBounds(-translateX, top, -translateX + width, top + height)
        } else {
            val right = recyclerView.width + translateX
            drawable.setBounds(right - width, top, right, top + height)
        }
    }

    private fun handleDraw(canvas: Canvas) {
        val display = display
        val time = SystemClock.elapsedRealtime()
        val passed = time - display.first
        if (!display.second && passed >= TRANSITION_OUT_DELAY + TRANSITION_OUT) {
            geometry = null
            return
        }
        if (!hasScrollableContent()) {
            hideFastScroller()
            return
        }
        val activeGeometry = fastScrolling?.geometry
            ?: geometry
            ?: scrollGeometry()?.also { geometry = it }
            ?: return
        val shouldInvalidate = display.second && passed < TRANSITION_IN ||
            !display.second && passed >= TRANSITION_OUT_DELAY &&
            passed < TRANSITION_OUT_DELAY + TRANSITION_OUT
        val stateValue = (if (display.second) {
            passed.toFloat() / TRANSITION_IN
        } else {
            1f - (passed - TRANSITION_OUT_DELAY).toFloat() / TRANSITION_OUT
        }).coerceIn(0f, 1f)

        if (stateValue > 0f) {
            val rtl = recyclerView.layoutDirection == RecyclerView.LAYOUT_DIRECTION_RTL
            val fastScrolling = fastScrolling
            val scrollValue = (if (fastScrolling != null) {
                calculateOffset(activeGeometry, fastScrolling)
            } else {
                currentOffset(activeGeometry)
            }).coerceIn(0f, 1f)
            val thumbY = ((recyclerView.height - activeGeometry.thumbHeight).coerceAtLeast(0) *
                scrollValue).roundToInt()
            val maxWidth = maxOf(maxThumbWidth, trackDrawable.intrinsicWidth)
            val translateX = (maxWidth * (1f - stateValue)).roundToInt()

            val trackWidth = trackDrawable.intrinsicWidth
            val trackExtra = (maxWidth - trackWidth) / 2
            trackDrawable.alpha = (stateValue * 255).roundToInt()
            if (rtl) {
                trackDrawable.setBounds(
                    trackExtra - translateX, 0,
                    trackExtra + trackWidth - translateX, recyclerView.height,
                )
            } else {
                trackDrawable.setBounds(
                    recyclerView.width - trackExtra - trackWidth + translateX, 0,
                    recyclerView.width - trackExtra + translateX, recyclerView.height,
                )
            }
            trackDrawable.draw(canvas)

            val thumbWidth = interpolatedThumbWidth(
                normalThumbWidth,
                pressedThumbWidth,
                pressedFraction,
            )
            val normalAlpha = (stateValue * (1f - pressedFraction) * 255).roundToInt()
            val pressedAlpha = (stateValue * pressedFraction * 255).roundToInt()
            if (normalAlpha > 0) {
                normalThumbDrawable.alpha = normalAlpha
                setThumbBounds(
                    normalThumbDrawable,
                    thumbWidth,
                    thumbY,
                    activeGeometry.thumbHeight,
                    translateX,
                    rtl,
                )
                normalThumbDrawable.draw(canvas)
            }
            if (pressedAlpha > 0) {
                pressedThumbDrawable.alpha = pressedAlpha
                setThumbBounds(
                    pressedThumbDrawable,
                    thumbWidth,
                    thumbY,
                    activeGeometry.thumbHeight,
                    translateX,
                    rtl,
                )
                pressedThumbDrawable.draw(canvas)
            }
        }

        if (shouldInvalidate) {
            recyclerView.invalidate()
        }
    }

    init {
        recyclerView.addOnScrollListener(scrollListener)
        recyclerView.addOnItemTouchListener(touchListener)
        recyclerView.addItemDecoration(object : RecyclerView.ItemDecoration() {
            override fun onDrawOver(c: Canvas, parent: RecyclerView, state: RecyclerView.State) =
                handleDraw(c)
        })
    }
}
