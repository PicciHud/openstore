package com.looker.droidify.ui.appList

import android.content.Context
import android.graphics.Canvas
import android.graphics.Path
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ViewConfiguration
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

    override fun dispatchDraw(canvas: Canvas) {
        val save = canvas.save()
        canvas.clipPath(outline)
        super.dispatchDraw(canvas)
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
