package com.looker.droidify.widget

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.RippleDrawable
import android.view.View
import android.view.ViewGroup
import androidx.core.view.updateLayoutParams
import com.google.android.material.color.MaterialColors
import com.google.android.material.shape.MaterialShapeDrawable
import com.google.android.material.shape.ShapeAppearanceModel
import com.looker.droidify.R

/** Place of a row in a segmented list (Material 3 Expressive): the ends get large corners. */
enum class Segment {
    SINGLE,
    FIRST,
    MIDDLE,
    LAST,
    ;

    val roundTop: Boolean get() = this == SINGLE || this == FIRST
    val roundBottom: Boolean get() = this == SINGLE || this == LAST

    companion object {
        fun of(position: Int, count: Int): Segment = when {
            count <= 1 -> SINGLE
            position <= 0 -> FIRST
            position >= count - 1 -> LAST
            else -> MIDDLE
        }
    }
}

/**
 * Draws a row of a segmented list: a filled container with large corners at the ends of the
 * group and small corners between rows, a ripple clipped to the same shape, and a small gap above
 * every row but the first.
 */
fun View.applySegment(segment: Segment) {
    // A recycled row that keeps its place in the group keeps its drawables: long lists do not
    // allocate new ones at every bind.
    if (getTag(R.id.segment_tag) == segment) return
    setTag(R.id.segment_tag, segment)
    val outer = resources.getDimension(R.dimen.segment_corner_outer)
    val inner = resources.getDimension(R.dimen.segment_corner_inner)
    val top = if (segment.roundTop) outer else inner
    val bottom = if (segment.roundBottom) outer else inner
    val shape = ShapeAppearanceModel.builder()
        .setTopLeftCornerSize(top)
        .setTopRightCornerSize(top)
        .setBottomLeftCornerSize(bottom)
        .setBottomRightCornerSize(bottom)
        .build()
    val container = MaterialShapeDrawable(shape).apply {
        fillColor = ColorStateList.valueOf(
            MaterialColors.getColor(
                this@applySegment,
                com.google.android.material.R.attr.colorSurfaceContainer,
            ),
        )
    }
    val mask = MaterialShapeDrawable(shape).apply {
        fillColor = ColorStateList.valueOf(Color.WHITE)
    }
    val ripple = MaterialColors.getColor(this, android.R.attr.colorControlHighlight)
    background = RippleDrawable(ColorStateList.valueOf(ripple), container, mask)
    updateLayoutParams<ViewGroup.MarginLayoutParams> {
        val gap = resources.getDimensionPixelSize(R.dimen.segment_gap)
        topMargin = if (segment.roundTop) 0 else gap
    }
}
