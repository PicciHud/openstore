package com.looker.droidify.ui.appList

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
): ListFabController {
    recyclerView.systemBarsPadding()
    if (enabled) {
        with(searchFab) { systemBarsMargin(16.dp) }
        with(scrollToTop) { systemBarsMargin(16.dp) }
    }
    val controls = ListFabController(
        root = root,
        recyclerView = recyclerView,
        searchFab = searchFab,
        scrollToTop = scrollToTop,
        enabled = enabled,
        hasApps = hasApps,
        onScroll = onScroll,
        initiallyAtTop = !recyclerView.canScrollVertically(-1),
    )
    recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
        override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
            val atTop = !recyclerView.canScrollVertically(-1)
            controls.batch {
                controls.setAtTop(atTop)
                if (atTop || (dy != 0 && recyclerView.scrollState != RecyclerView.SCROLL_STATE_IDLE)) {
                    onScroll(dy > 0, atTop)
                }
            }
        }
    })
    RecyclerFastScroller(
        recyclerView = recyclerView,
        onScrollDirection = { direction ->
            controls.batch { onScroll(direction, false) }
        },
        hasApps = hasApps,
    )
    if (!enabled) return controls
    scrollToTop.setOnClickListener {
        it.performTickFeedback()
        controls.scrollListToTop()
    }
    searchFab.setOnClickListener {
        it.performTickFeedback()
        onSearch()
    }
    return controls
}
