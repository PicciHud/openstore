package com.looker.droidify.ui.appList

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.core.view.drawToBitmap
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.abs

/** Keep horizontal swipes inside the rail while letting vertical gestures scroll Explore. */
class NewAppsPager(context: Context, attrs: AttributeSet) : RecyclerView(context, attrs) {
    private val outline = Path()

    // Clip the visible end of the next column too, so its preview has the same rounded edges.
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val corner = 20f * resources.displayMetrics.density
        outline.rewind()
        outline.addRoundRect(0f, 0f, w.toFloat(), h.toFloat(), corner, corner, Path.Direction.CW)
    }

    private var outgoing: Bitmap? = null
    private val fadePaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private var progress = 0f

    // Keep only the visible strip while RecyclerView reuses its children for the first page.
    internal fun captureLastPage() {
        outgoing = drawToBitmap()
        progress = 0f
    }

    internal fun setWrapProgress(fraction: Float) {
        progress = fraction
        if (fraction >= 1f) outgoing = null
        invalidate()
    }

    override fun dispatchDraw(canvas: Canvas) {
        val save = canvas.save()
        canvas.clipPath(outline)
        val last = outgoing
        if (last == null) {
            super.dispatchDraw(canvas)
        } else {
            val travel = minOf(width * 0.24f, 112f * resources.displayMetrics.density)
            // Bring the first page up to full opacity under the outgoing page. Two
            // half-transparent layers would expose the background at the midpoint.
            val incoming = wrapIncomingAlpha(progress)
            if (incoming > 0) {
                val layer = canvas.saveLayerAlpha(0f, 0f, width.toFloat(), height.toFloat(), incoming)
                canvas.translate(travel * (1f - progress), 0f)
                super.dispatchDraw(canvas)
                canvas.restoreToCount(layer)
            }
            fadePaint.alpha = wrapOutgoingAlpha(progress)
            canvas.drawBitmap(last, travel * progress, 0f, fadePaint)
        }
        canvas.restoreToCount(save)
    }

    internal var onDragEnd: ((Boolean) -> Unit)? = null
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var startX = 0f
    private var startY = 0f

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                onDragEnd?.invoke(false)
                startX = event.x
                startY = event.y
                parent.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = abs(event.x - startX)
                val dy = abs(event.y - startY)
                if (dy > slop && dy > dx) parent.requestDisallowInterceptTouchEvent(false)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val forward = if (layoutDirection == LAYOUT_DIRECTION_RTL) event.x - startX else startX - event.x
                onDragEnd?.invoke(event.actionMasked == MotionEvent.ACTION_UP &&
                    scrollState == SCROLL_STATE_DRAGGING && forward > slop)
                parent.requestDisallowInterceptTouchEvent(false)
            }
        }
        return super.dispatchTouchEvent(event)
    }
}

internal fun wrapIncomingAlpha(progress: Float): Int = (510f * progress).toInt().coerceAtMost(255)

internal fun wrapOutgoingAlpha(progress: Float): Int = ((1f - progress) * 255).toInt()
