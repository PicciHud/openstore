package com.looker.droidify.ui.tabsFragment

import android.view.View
import androidx.core.view.isInvisible
import com.looker.droidify.ui.PagePopGesture

/** New apps shares the toolbar and navigation with Explore. Only its list moves. */
internal class NewAppsBackPreview(
    private val pager: View,
    private val pageView: () -> View?,
    close: () -> Boolean,
) {
    private val gesture = PagePopGesture(pageView, close)
    private var active = false

    fun start(touchX: Float) {
        val page = pageView() ?: return
        gesture.start(touchX)
        page.bringToFront()
        pager.isInvisible = false
        active = true
    }

    fun progressed(progress: Float) {
        if (active) gesture.progressed(progress)
    }

    fun cancel() {
        if (!active) return
        active = false
        gesture.cancelled { pager.isInvisible = pageView() != null }
    }

    /** Return false for ordinary Back events without a gesture. */
    fun commit(): Boolean {
        if (!active) return false
        active = false
        gesture.commit()
        pager.isInvisible = pageView() != null
        return true
    }

    fun reset() {
        active = false
        gesture.reset()
        pager.isInvisible = pageView() != null
    }
}
