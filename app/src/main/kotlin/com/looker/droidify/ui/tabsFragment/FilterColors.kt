package com.looker.droidify.ui.tabsFragment

import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import com.looker.droidify.model.CategoryGroup

internal data class FilterColors(@ColorInt val dark: Int, @ColorInt val pastel: Int) {
    companion object {
        fun forGroup(group: CategoryGroup) = forIndex(group.ordinal)

        // Reserve all category slots, even for groups absent from the current catalog.
        fun forRepository(position: Int) = forIndex(CategoryGroup.entries.size + position)

        private fun forIndex(index: Int): FilterColors {
            // A step near the golden angle separates adjacent chips in one to three columns.
            // Vary lightness within a pastel range and shift it when the hue wheel repeats.
            val hue = (268 + 137 * (index % 360)) % 360
            val tone = (5 * (index % 9) + index / 360) % 9
            val hsl = floatArrayOf(hue.toFloat(), 0.79f, 0.76f + tone * 0.01f)
            val pastel = ColorUtils.HSLToColor(hsl)
            hsl[1] = 0.60f
            hsl[2] = 0.20f + tone * 0.005f
            return FilterColors(ColorUtils.HSLToColor(hsl), pastel)
        }
    }
}
