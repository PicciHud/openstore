package com.looker.droidify.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.view.View
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator

/**
 * The mapping from back-gesture progress to the transform of the closing page.
 */
internal object PagePopMotion {
    /** Two fifths of the page width at full progress, toward the side the gesture began. */
    fun translationX(width: Int, progress: Float, fromLeft: Boolean): Float =
        width * 0.40f * progress.coerceIn(0f, 1f) * if (fromLeft) -1f else 1f

    fun scale(progress: Float): Float = 1f - 0.10f * progress.coerceIn(0f, 1f)
}

/**
 * The closing page follows a predictive back gesture: it slides toward the side the gesture
 * started from and shrinks a little, over the screen underneath that the caller reveals.
 * On commit the fragment transaction removes the page while the same motion runs to its end;
 * on cancel the page springs back and settles through [cancelled]. Alpha belongs to the page
 * removal animation, so the gesture moves translation and scale only.
 *
 * Below Android 13, or with button navigation, the gesture methods are never called and the
 * commit falls through to a plain close.
 */
internal class PagePopGesture(
    private val pageView: () -> View?,
    private val close: () -> Boolean,
) {
    private var fromLeft = true
    private var progress = 0f
    private var animator: ValueAnimator? = null

    fun start(touchX: Float) {
        stopAnimator()
        progress = 0f
        val view = pageView() ?: return
        fromLeft = touchX < view.width / 2f
    }

    fun progressed(gestureProgress: Float) {
        stopAnimator()
        progress = gestureProgress.coerceIn(0f, 1f)
        val view = pageView() ?: return
        apply(view, progress, fromLeft)
    }

    fun commit() {
        // The page, the progress and the side are captured before the close: the fragment is
        // removed right away, and the exit continues on the view that is animating out.
        val view = pageView()
        val current = progress
        val towardLeft = fromLeft
        progress = 0f
        val closed = close()
        when {
            view == null -> Unit
            !closed -> reset(view)
            current > 0f -> animate(view, current, 1f, towardLeft, EXIT_DURATION)
            else -> Unit
        }
    }

    fun cancelled(onSettled: () -> Unit) {
        val view = pageView()
        val current = progress
        progress = 0f
        when {
            view == null -> onSettled()
            current > 0f -> animate(view, current, 0f, fromLeft, CANCEL_DURATION, onSettled)
            else -> {
                reset(view)
                onSettled()
            }
        }
    }

    /** A lifecycle or navigation change can interrupt the gesture without a cancel event. */
    fun reset() {
        stopAnimator()
        progress = 0f
        pageView()?.let { reset(it) }
    }

    private fun animate(
        view: View,
        from: Float,
        to: Float,
        towardLeft: Boolean,
        duration: Long,
        onEnd: () -> Unit = {},
    ) {
        stopAnimator()
        val motion = ValueAnimator.ofFloat(from, to).apply {
            this.duration = duration
            interpolator = if (to > from) AccelerateInterpolator() else DecelerateInterpolator()
            addUpdateListener { animation ->
                apply(view, animation.animatedValue as Float, towardLeft)
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (animator === animation) animator = null
                    if (to <= 0f) reset(view)
                    onEnd()
                }
            })
        }
        animator = motion
        motion.start()
    }

    /** At progress zero the mapping itself is the identity transform. */
    private fun apply(view: View, progress: Float, towardLeft: Boolean) {
        view.translationX = PagePopMotion.translationX(view.width, progress, towardLeft)
        view.scaleX = PagePopMotion.scale(progress)
        view.scaleY = PagePopMotion.scale(progress)
    }

    private fun reset(view: View) {
        view.translationX = 0f
        view.scaleX = 1f
        view.scaleY = 1f
    }

    private fun stopAnimator() {
        animator?.cancel()
        animator = null
    }

    private companion object {
        /** The page removal animation lasts 125 ms: the exit matches it. */
        private const val EXIT_DURATION = 125L
        private const val CANCEL_DURATION = 200L
    }
}
