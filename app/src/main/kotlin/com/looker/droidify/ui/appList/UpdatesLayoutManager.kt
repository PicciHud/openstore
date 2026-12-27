package com.looker.droidify.ui.appList

import android.content.Context
import android.graphics.Rect
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

/** Hiding the bar must not make Updates fit and immediately scroll back to the top. */
internal class UpdatesLayoutManager(
    context: Context,
    private val barSpace: () -> Int,
) : LinearLayoutManager(context) {
    private val bounds = Rect()

    override fun calculateExtraLayoutSpace(state: RecyclerView.State, extraLayoutSpace: IntArray) {
        super.calculateExtraLayoutSpace(state, extraLayoutSpace)
        // Keep both ends measurable for a near-fit list, even after a short header scrolls off.
        val space = barSpace()
        extraLayoutSpace[0] = maxOf(extraLayoutSpace[0], space)
        extraLayoutSpace[1] = maxOf(extraLayoutSpace[1], space)
    }

    fun canHideBar(): Boolean {
        if (itemCount == 0 || childCount == 0) return false
        val space = barSpace()
        if (space == 0) return true
        // An end outside the extra layout space already proves the list is long enough.
        val first = findViewByPosition(0) ?: return true
        val last = findViewByPosition(itemCount - 1) ?: return true
        getDecoratedBoundsWithMargins(first, bounds)
        val top = bounds.top
        getDecoratedBoundsWithMargins(last, bounds)
        return bounds.bottom - top > height - paddingTop - paddingBottom + space
    }
}
