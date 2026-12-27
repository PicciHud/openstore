package com.looker.droidify.ui.appList

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.google.android.material.color.MaterialColors
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Page dots whose active dot expands into a pill. The continuous scroll position drives the draw
 * directly: a drag and an automatic advance therefore produce the same transition, without a
 * layout pass or a competing animator for every frame.
 */
class ExpandingDotsIndicator(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private val dotSize = 6f * resources.displayMetrics.density
    private val dotGap = 6f * resources.displayMetrics.density
    private val activeExtraWidth = 12f * resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = MaterialColors.getColor(
            this@ExpandingDotsIndicator,
            androidx.appcompat.R.attr.colorPrimary,
        )
    }
    private val bounds = RectF()

    var pageCount: Int = 0
        private set

    var scrollPosition: Float = 0f
        private set

    private var wrapFrom = -1
    private var wrapProgress = 0f

    internal fun setWrapProgress(from: Int, progress: Float) {
        wrapFrom = if (progress < 1f) from else -1
        wrapProgress = progress
        invalidate()
    }

    internal fun setPageCount(count: Int) {
        val newCount = count.coerceAtLeast(0)
        if (pageCount == newCount) return
        pageCount = newCount
        scrollPosition = scrollPosition.coerceIn(0f, lastPage(newCount))
        requestLayout()
        invalidate()
    }

    /** Only redraws: the measured width already reserves room for one expanded dot. */
    internal fun setScrollPosition(position: Float) {
        val newPosition = position.coerceIn(0f, lastPage(pageCount))
        if (scrollPosition == newPosition) return
        scrollPosition = newPosition
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredWidth = (paddingLeft + paddingRight + contentWidth(pageCount)).roundToInt()
        val desiredHeight = (paddingTop + paddingBottom + dotSize).roundToInt()
        setMeasuredDimension(
            resolveSize(maxOf(desiredWidth, suggestedMinimumWidth), widthMeasureSpec),
            resolveSize(maxOf(desiredHeight, suggestedMinimumHeight), heightMeasureSpec),
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (pageCount == 0) return
        var left = paddingLeft +
            (width - paddingLeft - paddingRight - contentWidth(pageCount)) / 2f
        val top = paddingTop + (height - paddingTop - paddingBottom - dotSize) / 2f
        for (index in 0 until pageCount) {
            val expansion = if (wrapFrom >= 0) {
                wrapDotExpansion(wrapFrom, wrapProgress, index)
            } else {
                dotExpansion(scrollPosition, index)
            }
            val dotWidth = dotSize + activeExtraWidth * expansion
            paint.alpha = ((INACTIVE_ALPHA + (1f - INACTIVE_ALPHA) * expansion) * 255).roundToInt()
            bounds.set(left, top, left + dotWidth, top + dotSize)
            canvas.drawRoundRect(bounds, dotSize / 2f, dotSize / 2f, paint)
            left += dotWidth + dotGap
        }
    }

    /** One expanded dot always fits; adjacent transition weights add up to one. */
    private fun contentWidth(count: Int): Float =
        if (count == 0) 0f else count * dotSize + (count - 1) * dotGap + activeExtraWidth

    private fun lastPage(count: Int): Float = (count - 1).coerceAtLeast(0).toFloat()

    private companion object {
        const val INACTIVE_ALPHA = 0.32f
    }
}

/** The outgoing and incoming dots share one continuous expansion during a page transition. */
internal fun dotExpansion(position: Float, index: Int): Float =
    (1f - abs(position - index)).coerceIn(0f, 1f)

/** Transfer the pill directly between the two app pages, skipping the manual arrow. */
internal fun wrapDotExpansion(from: Int, progress: Float, index: Int): Float = when (index) {
    0 -> progress
    from -> 1f - progress
    else -> 0f
}
