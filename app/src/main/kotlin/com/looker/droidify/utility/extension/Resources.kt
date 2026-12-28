@file:Suppress("PackageDirectoryMismatch")

package com.looker.droidify.utility.extension.resources

import android.content.Context
import android.content.res.Resources
import android.text.TextPaint
import android.text.style.MetricAffectingSpan
import androidx.core.content.res.ResourcesCompat
import com.looker.droidify.R
import kotlin.math.roundToInt

/** ResourcesCompat caches bundled fonts and supports the pre-O resource loader. */
internal object TypefaceExtra {
    fun regular(context: Context) = ResourcesCompat.getFont(context, R.font.nunito_regular)
    fun medium(context: Context) = ResourcesCompat.getFont(context, R.font.nunito_medium)
    fun heading(context: Context) = ResourcesCompat.getFont(context, R.font.nunito_semibold)
    fun bold(context: Context) = ResourcesCompat.getFont(context, R.font.nunito_bold)

    // TypefaceSpan(Typeface) requires API 28. Measure and draw with the same face on API 24+.
    class Summary(context: Context) : MetricAffectingSpan() {
        private val font = medium(context)

        override fun updateMeasureState(textPaint: TextPaint) {
            textPaint.typeface = font
        }

        override fun updateDrawState(textPaint: TextPaint) = updateMeasureState(textPaint)
    }
}

fun Resources.sizeScaled(size: Int): Int {
    return (size * displayMetrics.density).roundToInt()
}
