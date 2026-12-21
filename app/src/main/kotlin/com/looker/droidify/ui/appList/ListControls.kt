package com.looker.droidify.ui.appList

import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.looker.droidify.databinding.RecyclerViewWithFabBinding
import com.looker.droidify.utility.common.extension.dp
import com.looker.droidify.utility.common.extension.performTickFeedback
import com.looker.droidify.utility.common.extension.systemBarsMargin
import com.looker.droidify.utility.common.extension.systemBarsPadding
import com.looker.droidify.widget.RecyclerFastScroller

/** The same scroll gestures and floating controls for the home lists and New apps. */
internal fun RecyclerViewWithFabBinding.bindListControls(
    enabled: Boolean,
    onSearch: () -> Unit,
    onScroll: (scrollingDown: Boolean, atTop: Boolean) -> Unit,
    hasApps: () -> Boolean,
) {
    recyclerView.systemBarsPadding()
    recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
        override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
            val atTop = !recyclerView.canScrollVertically(-1)
            scrollToTop.isInvisible = !enabled || atTop
            if (atTop || (dy != 0 && recyclerView.scrollState != RecyclerView.SCROLL_STATE_IDLE)) {
                onScroll(dy > 0, atTop)
            }
        }
    })
    RecyclerFastScroller(
        recyclerView = recyclerView,
        onScrollDirection = { onScroll(it, false) },
        hasApps = hasApps,
    )
    searchFab.isVisible = enabled
    if (!enabled) return
    scrollToTop.setOnClickListener {
        it.performTickFeedback()
        recyclerView.stopScroll()
        (recyclerView.layoutManager as LinearLayoutManager).scrollToPositionWithOffset(0, 0)
        onScroll(false, true)
    }
    with(searchFab) {
        setOnClickListener {
            it.performTickFeedback()
            onSearch()
        }
        systemBarsMargin(16.dp)
    }
}

internal fun RecyclerViewWithFabBinding.setSearchFabVisible(visible: Boolean) {
    if (visible) searchFab.show() else searchFab.hide()
}
