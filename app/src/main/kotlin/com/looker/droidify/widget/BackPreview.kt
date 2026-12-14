package com.looker.droidify.widget

import android.graphics.Outline
import android.view.View
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import androidx.activity.BackEventCompat

/**
 * Predictive back preview for a page of the fragment stack of MainActivity: while the back
 * gesture is in progress the page shrinks, moves towards the side of the gesture and rounds its
 * corners. A cancelled gesture brings the page back; a completed one leaves it as it is, and the
 * closing animation of the fragment transaction starts from there.
 */
class BackPreview {

    private var view: View? = null
    private var cornerRadius = 0f

    private val roundedOutline = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            outline.setRoundRect(0, 0, view.width, view.height, cornerRadius)
        }
    }

    fun start(target: View?) {
        view?.let(::reset)
        view = target
        target ?: return
        target.animate().cancel()
        target.outlineProvider = roundedOutline
        target.clipToOutline = true
    }

    fun progress(backEvent: BackEventCompat) {
        val target = view ?: return
        val progress = backEvent.progress
        val scale = 1f - MAX_SCALE_REDUCTION * progress
        val direction = if (backEvent.swipeEdge == BackEventCompat.EDGE_RIGHT) -1 else 1
        target.scaleX = scale
        target.scaleY = scale
        val density = target.resources.displayMetrics.density
        target.translationX = direction * MAX_SHIFT_DP * density * progress
        cornerRadius = MAX_CORNER_DP * density * progress
        target.invalidateOutline()
    }

    /** The gesture was cancelled: animate the page back to its place. */
    fun cancel() {
        val target = view ?: return
        view = null
        target.animate()
            .scaleX(1f)
            .scaleY(1f)
            .translationX(0f)
            .setDuration(CANCEL_DURATION_MS)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction { if (view !== target) reset(target) }
            .start()
    }

    /**
     * The gesture was completed, or Back came without a gesture: the page is about to be replaced.
     * Returns true when a gesture preview was shown, so the page can close with a short fade.
     */
    fun finish(): Boolean {
        val previewed = view != null
        view = null
        return previewed
    }

    private fun reset(target: View) {
        target.animate().cancel()
        target.scaleX = 1f
        target.scaleY = 1f
        target.translationX = 0f
        target.outlineProvider = ViewOutlineProvider.BACKGROUND
        target.clipToOutline = false
        cornerRadius = 0f
    }

    private companion object {
        const val MAX_SCALE_REDUCTION = 0.15f
        const val MAX_SHIFT_DP = 24
        const val MAX_CORNER_DP = 32
        const val CANCEL_DURATION_MS = 100L
    }
}
