package com.looker.droidify.ui.appList

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.core.view.doOnLayout
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.looker.droidify.utility.common.extension.dp

/** The visibility rules shared by the home lists and the full New apps list. */
internal data class ListFabState(
    val searchVisible: Boolean,
    val arrowVisible: Boolean,
)

internal fun listFabState(
    enabled: Boolean,
    searchRequested: Boolean,
    atTop: Boolean,
    hasApps: Boolean,
    searchExpanded: Boolean = false,
): ListFabState = ListFabState(
    searchVisible = enabled && !searchExpanded && (searchRequested || !hasApps),
    arrowVisible = enabled && !searchExpanded && hasApps && !atTop,
)

/** When both controls are visible, the arrow rests one search-button height plus the gap above it. */
internal fun arrowTranslationY(searchVisible: Boolean, searchHeight: Int, gap: Int): Float =
    if (searchVisible) -(searchHeight + gap).toFloat() else 0f

/**
 * Animates only graphic properties. In particular, neither button becomes GONE while its list is
 * enabled: ConstraintLayout would move the other button and request a layout during the scroll.
 */
internal class ListFabController(
    private val root: View,
    private val recyclerView: RecyclerView,
    private val searchFab: FloatingActionButton,
    private val scrollToTop: FloatingActionButton,
    private val enabled: Boolean,
    private val hasApps: () -> Boolean,
    private val onScroll: (scrollingDown: Boolean, atTop: Boolean) -> Unit,
    initiallyAtTop: Boolean,
) {
    private val duration = searchFab.resources.getInteger(
        android.R.integer.config_shortAnimTime,
    ).toLong()
    private val arrowGap = with(searchFab) { 8.dp }
    private val searchAnimator = FabPropertyAnimator(
        view = searchFab,
        hiddenVisibility = if (enabled) View.INVISIBLE else View.GONE,
        duration = duration,
    )
    private val arrowAnimator = FabPropertyAnimator(
        view = scrollToTop,
        hiddenVisibility = View.INVISIBLE,
        duration = duration,
    )

    private var searchRequested = true
    private var searchExpanded = false
    private var atTop = initiallyAtTop
    private var renderedState: ListFabState? = null
    private var batchDepth = 0
    private var dirty = false
    private var rootBottom = root.bottom
    private var closed = false

    private val layoutListener = View.OnLayoutChangeListener { _, _, _, _, bottom, _, _, _, _ ->
        val oldBottom = rootBottom
        val delta = bottom - oldBottom
        rootBottom = bottom
        if (!closed && delta != 0 && oldBottom != 0 && bottom != 0) {
            // Bottom-constraint layout moved both buttons by delta. Cancel that visual jump, then
            // animate to their resting places while the bottom bar gives or takes its space.
            searchFab.translationY -= delta.toFloat()
            scrollToTop.translationY -= delta.toFloat()
            render(animate = true, force = true)
        }
    }

    init {
        render(animate = false)
        root.addOnLayoutChangeListener(layoutListener)
        searchFab.doOnLayout {
            // The first layout supplies the button height used by the arrow's resting position.
            render(animate = false, force = true)
        }
    }

    // Keep tracking scroll state while hidden so closing search restores the right controls.
    fun setSearchExpanded(expanded: Boolean) {
        if (searchExpanded == expanded) return
        searchExpanded = expanded
        invalidate()
    }

    fun setSearchVisible(visible: Boolean) {
        if (searchRequested == visible) return
        searchRequested = visible
        invalidate()
    }

    fun setAtTop(top: Boolean) {
        if (atTop == top) return
        atTop = top
        invalidate()
    }

    /** Re-reads the adapter after a data change without restarting an unchanged transition. */
    fun refresh() {
        invalidate()
    }

    /** The arrow and an explicit search submit use the same jump and navigation update. */
    fun scrollListToTop() {
        if (closed) return
        val manager = recyclerView.layoutManager as? LinearLayoutManager ?: return
        batch {
            recyclerView.stopScroll()
            manager.scrollToPositionWithOffset(0, 0)
            setAtTop(true)
            onScroll(false, true)
        }
    }

    /** Coalesces the arrow and navigation callbacks of one scroll event into one transition. */
    fun batch(block: () -> Unit) {
        batchDepth++
        try {
            block()
        } finally {
            batchDepth--
            if (batchDepth == 0 && dirty) render(animate = true)
        }
    }

    fun close() {
        closed = true
        root.removeOnLayoutChangeListener(layoutListener)
        searchAnimator.cancel()
        arrowAnimator.cancel()
    }

    private fun invalidate() {
        if (batchDepth > 0) {
            dirty = true
            return
        }
        render(animate = true)
    }

    private fun render(animate: Boolean, force: Boolean = false) {
        if (closed) return
        val state = listFabState(
            enabled = enabled,
            searchRequested = searchRequested,
            atTop = atTop,
            hasApps = hasApps(),
            searchExpanded = searchExpanded,
        )
        val previous = renderedState
        if (!force && state == previous) {
            dirty = false
            return
        }
        renderedState = state
        dirty = false
        val searchChanged = previous?.searchVisible != state.searchVisible
        val arrowChanged = previous?.arrowVisible != state.arrowVisible
        if (force || searchChanged) {
            searchAnimator.animateTo(
                visible = state.searchVisible,
                translationY = 0f,
                animate = animate,
            )
        }
        if (force || arrowChanged || searchChanged) {
            arrowAnimator.animateTo(
                visible = state.arrowVisible,
                translationY = arrowTranslationY(
                    searchVisible = state.searchVisible,
                    searchHeight = searchFab.height,
                    gap = arrowGap,
                ),
                animate = animate,
            )
        }
    }
}

/** One cancellable animator per button; a reversal starts from the currently displayed values. */
private class FabPropertyAnimator(
    private val view: View,
    private val hiddenVisibility: Int,
    private val duration: Long,
) {
    private var animator: ValueAnimator? = null

    fun animateTo(visible: Boolean, translationY: Float, animate: Boolean) {
        cancel()
        view.isClickable = visible
        view.isFocusable = visible
        if (!animate || !view.isLaidOut) {
            view.alpha = if (visible) 1f else 0f
            view.scaleX = if (visible) 1f else HIDDEN_SCALE
            view.scaleY = if (visible) 1f else HIDDEN_SCALE
            if (visible) view.translationY = translationY
            view.visibility = if (visible) View.VISIBLE else hiddenVisibility
            return
        }

        if (visible) {
            if (view.visibility != View.VISIBLE) {
                // Alpha is zero while invisible: choose the new resting place without a visible jump.
                view.translationY = translationY
            }
            view.visibility = View.VISIBLE
        }
        val startAlpha = view.alpha
        val startScale = view.scaleX
        val startTranslation = view.translationY
        val endAlpha = if (visible) 1f else 0f
        val endScale = if (visible) 1f else HIDDEN_SCALE
        // A disappearing arrow fades where it is; it never travels while becoming invisible.
        val endTranslation = if (visible) translationY else startTranslation
        if (startAlpha == endAlpha && startScale == endScale && startTranslation == endTranslation) {
            view.visibility = if (visible) View.VISIBLE else hiddenVisibility
            return
        }

        val animator = ValueAnimator.ofFloat(0f, 1f)
        this.animator = animator
        animator.duration = duration
        animator.interpolator = AccelerateDecelerateInterpolator()
        animator.addUpdateListener { animation ->
            if (this.animator !== animation) return@addUpdateListener
            val fraction = animation.animatedValue as Float
            view.alpha = interpolate(startAlpha, endAlpha, fraction)
            val scale = interpolate(startScale, endScale, fraction)
            view.scaleX = scale
            view.scaleY = scale
            view.translationY = interpolate(startTranslation, endTranslation, fraction)
        }
        animator.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                if (this@FabPropertyAnimator.animator !== animation) return
                this@FabPropertyAnimator.animator = null
                view.alpha = endAlpha
                view.scaleX = endScale
                view.scaleY = endScale
                view.translationY = endTranslation
                view.visibility = if (visible) View.VISIBLE else hiddenVisibility
            }
        })
        animator.start()
    }

    fun cancel() {
        val running = animator ?: return
        animator = null
        running.cancel()
    }

    private fun interpolate(start: Float, end: Float, fraction: Float): Float =
        start + (end - start) * fraction

    private companion object {
        const val HIDDEN_SCALE = 0.85f
    }
}
