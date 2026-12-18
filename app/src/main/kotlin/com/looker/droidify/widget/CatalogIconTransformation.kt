package com.looker.droidify.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import coil3.size.Size
import coil3.size.pxOrElse
import coil3.transform.Transformation

/**
 * Coil runs this on a worker and caches the result at the requested size. The view clips
 * the corners so the same shape applies to downloaded icons and the themed fallback.
 */
internal object CatalogIconTransformation : Transformation() {
    override val cacheKey = "openstore.catalogIcon"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        if (input.width == input.height && !input.hasAlpha()) return input

        val artwork = inspectIcon(input)
        val bounds = artwork.bounds
        val square = bounds.width() == bounds.height()
        val area = bounds.width() * bounds.height()
        if (square && artwork.opaquePixels == area) {
            // A solid square can fill the view once any transparent padding is removed.
            if (bounds.width() == input.width && bounds.height() == input.height) return input
            return Bitmap.createBitmap(input, bounds.left, bounds.top, bounds.width(), bounds.height())
        }

        val side = size.width.pxOrElse { maxOf(input.width, input.height) }
        val output = createBitmap(side, side)
        val canvas = Canvas(output)
        canvas.drawColor(iconBackground(artwork.dominantColor))

        // The rounded mask covers about 93% of the square. Already rounded tiles can fill it.
        // Otherwise fit the logo inside the largest safe centered square (82.9% of the side).
        val fill = square && artwork.opaquePixels >= area * 0.93f
        val logoSide = if (fill) side.toFloat() else side * 0.82f
        val scale = logoSide / maxOf(bounds.width(), bounds.height())
        val left = (side - bounds.width() * scale) / 2
        val top = (side - bounds.height() * scale) / 2
        val target = RectF(left, top, side - left, side - top)
        canvas.drawBitmap(input, bounds, target, Paint(Paint.FILTER_BITMAP_FLAG))
        return output
    }
}

private class IconArtwork(val bounds: Rect, val opaquePixels: Int, val dominantColor: Int)

/** Find visible bounds and the dominant color together, ignoring transparent padding. */
private fun inspectIcon(bitmap: Bitmap): IconArtwork {
    val width = bitmap.width
    val height = bitmap.height
    // Read a few rows at a time to avoid a second full-size pixel array on every cache miss.
    val rows = minOf(16, height)
    val pixels = IntArray(width * rows)
    val bounds = Rect()
    var opaque = 0
    // Three bits per channel group similar shades. Weight by alpha to discount soft shadows.
    val weights = IntArray(512)
    var bestWeight = 0
    var dominant = Color.TRANSPARENT
    for (y in 0 until height) {
        val offset = (y % rows) * width
        if (offset == 0) {
            bitmap.getPixels(pixels, 0, width, 0, y, width, minOf(rows, height - y))
        }
        for (x in 0 until width) {
            val pixel = pixels[offset + x]
            val alpha = Color.alpha(pixel)
            if (alpha == 0) continue
            bounds.union(x, y, x + 1, y + 1)
            if (alpha == 255) opaque++
            val bucket = (Color.red(pixel) shr 5) * 64 +
                (Color.green(pixel) shr 5) * 8 + (Color.blue(pixel) shr 5)
            weights[bucket] += alpha
            if (weights[bucket] > bestWeight) {
                bestWeight = weights[bucket]
                dominant = pixel or Color.BLACK
            }
        }
    }
    // Coil handles an empty image like a decode failure, including the usual icon retry.
    require(!bounds.isEmpty) { "Empty icon" }
    return IconArtwork(bounds, opaque, dominant)
}

/** Keep the logo visible even when its only color is the one used for the background. */
private fun iconBackground(color: Int): Int {
    val light = ColorUtils.blendARGB(color, Color.WHITE, 0.75f)
    val dark = ColorUtils.blendARGB(color, Color.BLACK, 0.70f)
    return if (ColorUtils.calculateContrast(color, light) >= ColorUtils.calculateContrast(color, dark)) {
        light
    } else {
        dark
    }
}
