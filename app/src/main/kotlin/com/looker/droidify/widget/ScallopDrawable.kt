package com.looker.droidify.widget

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import androidx.annotation.ColorInt
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * A filled scalloped circle (Material 3 Expressive "cookie" shape) with [lobes] round lobes, drawn
 * behind the app icon of the details screen.
 */
class ScallopDrawable(
    @ColorInt color: Int,
    private val lobes: Int = 9,
    private val depth: Float = 0.1f,
) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    private val path = Path()

    override fun onBoundsChange(bounds: Rect) {
        path.reset()
        val radius = min(bounds.width(), bounds.height()) / 2f
        val centerX = bounds.exactCenterX()
        val centerY = bounds.exactCenterY()
        for (step in 0 until STEPS) {
            val angle = 2 * PI * step / STEPS
            val r = radius * scallopRadius(angle, lobes, depth)
            val x = centerX + (r * cos(angle)).toFloat()
            val y = centerY + (r * sin(angle)).toFloat()
            if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
    }

    override fun draw(canvas: Canvas) {
        canvas.drawPath(path, paint)
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    private companion object {
        const val STEPS = 360
    }
}

/**
 * Radius of the scalloped outline at [angle], as a fraction of the full radius: 1 at the top of
 * each lobe, 1 - [depth] between two lobes.
 */
internal fun scallopRadius(angle: Double, lobes: Int, depth: Float): Double =
    1.0 - depth * (1.0 - cos(lobes * angle)) / 2.0
