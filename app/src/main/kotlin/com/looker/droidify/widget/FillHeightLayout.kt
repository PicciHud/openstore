package com.looker.droidify.widget

import android.content.Context
import android.util.AttributeSet
import android.widget.LinearLayout

/**
 * Fills the height of a list, and grows past it when its content needs more (short screens, large
 * text), so the list scrolls instead of cutting the content.
 */
class FillHeightLayout(context: Context, attrs: AttributeSet?) : LinearLayout(context, attrs) {

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(
            widthMeasureSpec,
            MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
        )
        if (measuredHeight < MeasureSpec.getSize(heightMeasureSpec)) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        }
    }
}
