package com.looker.droidify.ui.tabsFragment

import androidx.annotation.ColorInt

/** Stable category order, independent of which groups the enabled repositories contain. */
internal enum class FilterColors(@ColorInt val dark: Int, @ColorInt val pastel: Int) {
    PURPLE(0xff453759.toInt(), 0xffddc4ff.toInt()),
    BLUE(0xff263e55.toInt(), 0xffafdbff.toInt()),
    GREEN(0xff24483e.toInt(), 0xffa6e9d3.toInt()),
    PINK(0xff513742.toInt(), 0xffffc4d8.toInt()),
    AMBER(0xff51432b.toInt(), 0xffffdc9d.toInt()),
    ;

    companion object {
        fun forIndex(index: Int) = entries[index % entries.size]
    }
}
