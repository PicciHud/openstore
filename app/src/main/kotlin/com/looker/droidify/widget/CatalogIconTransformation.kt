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
import kotlin.math.abs

/**
 * Coil runs this on a worker and caches the result at the requested size. The view clips
 * the corners so the same shape applies to downloaded icons and the themed fallback.
 * Every color is measured on a canonical copy of the source, so the same icon produces the
 * same colors whatever size the view requested: the list, the detail and the rail agree.
 */
internal object CatalogIconTransformation : Transformation() {
    override val cacheKey = "openstore.catalogIcon.v5"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val matte = input.neutralCorners()
        if (matte == null && input.width == input.height && !input.hasAlpha()) return input

        val probe = input.colorProbe()
        val dominant = probe.dominantColor(matte)
        val artwork = inspectIcon(input, matte, dominant)
        val solidSquare = artwork.bounds.width() == artwork.bounds.height() &&
            artwork.opaquePixels == artwork.bounds.width() * artwork.bounds.height()
        val edgeColor = if (solidSquare && matte == null) null else input.edgeColor(artwork, matte)
        if (edgeColor == null && matte != null) {
            input.gradientTile(artwork, matte)?.let { return it }
        }
        val extend = edgeColor != null
        val bounds = if (extend) artwork.solidBounds else artwork.bounds
        if (!extend && solidSquare) {
            // A solid square can fill the view once any transparent padding is removed.
            if (bounds.width() == input.width && bounds.height() == input.height) return input
            return Bitmap.createBitmap(input, bounds.left, bounds.top, bounds.width(), bounds.height())
        }

        val side = size.width.pxOrElse { maxOf(input.width, input.height) }
        val output = createBitmap(side, side)
        val canvas = Canvas(output)
        val background = edgeColor ?: iconBackground(probe.representativeColor(matte))
        // Include padding on the shorter axis in the edge pass for non-square artwork.
        canvas.drawColor(if (extend && matte != null) matte else background)

        // The rounded mask covers about 93% of the square. Already rounded tiles can fill it.
        // Otherwise fit the logo inside the largest safe centered square (82.9% of the side).
        val fill = extend || (bounds.width() == bounds.height() &&
            artwork.opaquePixels >= bounds.width() * bounds.height() * 0.93f)
        val logoSide = if (fill) side.toFloat() else side * 0.82f
        val scale = logoSide / maxOf(bounds.width(), bounds.height())
        val left = (side - bounds.width() * scale) / 2
        val top = (side - bounds.height() * scale) / 2
        val target = RectF(left, top, side - left, side - top)
        canvas.drawBitmap(input, bounds, target, Paint(Paint.FILTER_BITMAP_FLAG))
        if (extend && matte != null) output.extendEdges(matte, background)
        return output
    }
}

/** Only the rail softens the white blend when a muted field replaces a small accent. */
internal data class CatalogColor(val color: Int, val mutedField: Boolean = false)

internal fun Bitmap.catalogColor(): CatalogColor = selectColor(neutralCorners(), forRail = true)

private class IconArtwork(
    val bounds: Rect,
    val solidBounds: Rect,
    val softBounds: Rect?,
    val opaquePixels: Int,
    val dominantColor: Int,
)

private fun Int.distanceTo(other: Int): Int = maxOf(
    abs(Color.red(this) - Color.red(other)),
    abs(Color.green(this) - Color.green(other)),
    abs(Color.blue(this) - Color.blue(other)),
)

/** Some sources flatten the space around a logo onto solid black or white. */
private fun Bitmap.neutralCorners(): Int? {
    val first = getPixel(0, 0)
    if (Color.alpha(first) != 255) return null
    val matte = when {
        first.distanceTo(Color.BLACK) <= 8 -> Color.BLACK
        first.distanceTo(Color.WHITE) <= 8 -> Color.WHITE
        else -> return null
    }
    fun matches(x: Int, y: Int): Boolean {
        val pixel = getPixel(x, y)
        return Color.alpha(pixel) == 255 && pixel.distanceTo(matte) <= 8
    }
    return matte.takeIf {
        matches(width - 1, 0) && matches(0, height - 1) && matches(width - 1, height - 1)
    }
}

/** Find the visible bounds of the artwork, ignoring transparent padding. */
private fun inspectIcon(bitmap: Bitmap, matte: Int?, dominantColor: Int): IconArtwork {
    val width = bitmap.width
    val height = bitmap.height
    // Read a few rows at a time to avoid a second full-size pixel array on every cache miss.
    val rows = minOf(16, height)
    val pixels = IntArray(width * rows)
    val bounds = Rect()
    val solidBounds = Rect()
    val softBounds = if (matte != null) Rect() else null
    var opaque = 0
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
            if (alpha < 224) softBounds?.union(x, y, x + 1, y + 1)
            // The matte is not artwork: it is not the solid background either.
            if (matte != null && pixel.distanceTo(matte) <= 20) continue
            // Exclude soft shadows when measuring an existing background.
            if (alpha >= 224) solidBounds.union(x, y, x + 1, y + 1)
        }
    }
    // Coil handles an empty image like a decode failure, including the usual icon retry.
    require(!bounds.isEmpty) { "Empty icon" }
    return IconArtwork(bounds, solidBounds, softBounds, opaque, dominantColor)
}

/** One canonical size for color analysis: the size the view requested never changes a color. */
private const val PROBE_SIDE = 128

/** The source at [PROBE_SIDE]: every color decision runs on this, never on the requested size. */
private fun Bitmap.colorProbe(): Bitmap = when {
    width == PROBE_SIDE && height == PROBE_SIDE -> this
    else -> Bitmap.createScaledBitmap(this, PROBE_SIDE, PROBE_SIDE, true)
}

/**
 * The most common color of the probe, alpha-weighted, without the matte: the reference for
 * the field behind a symbol, and the fallback when no color stands out. Three bits per
 * channel group similar shades, and the winner is its weighted average, which survives a
 * resample almost unchanged.
 */
private fun Bitmap.dominantColor(matte: Int?): Int {
    val weights = IntArray(512)
    val reds = IntArray(weights.size)
    val greens = IntArray(weights.size)
    val blues = IntArray(weights.size)
    var best = 0
    val pixels = IntArray(width * height)
    getPixels(pixels, 0, width, 0, 0, width, height)
    for (pixel in pixels) {
        val alpha = Color.alpha(pixel)
        if (alpha == 0) continue
        if (matte != null && pixel.distanceTo(matte) <= 20) continue
        val bucket = (Color.red(pixel) shr 5) * 64 +
            (Color.green(pixel) shr 5) * 8 + (Color.blue(pixel) shr 5)
        weights[bucket] += alpha
        reds[bucket] += Color.red(pixel) * alpha
        greens[bucket] += Color.green(pixel) * alpha
        blues[bucket] += Color.blue(pixel) * alpha
        if (weights[bucket] > weights[best]) best = bucket
    }
    val weight = weights[best]
    if (weight == 0) return matte ?: Color.BLACK
    return Color.rgb(reds[best] / weight, greens[best] / weight, blues[best] / weight)
}

/**
 * The color the icon is known by: the chromatic content wins over a flat backdrop, so a
 * colored logo is not drowned out by a white, black or gray artwork background. Bins of
 * 15 degrees group a gradient by hue; a color that covers too little of the icon is a
 * detail, and the plain dominant color is used instead. The transformation measures this
 * on the canonical probe, so its result never depends on the requested size.
 */
internal fun Bitmap.representativeColor(matte: Int?): Int = selectColor(matte, forRail = false).color

private const val MIN_CHROMA = 40

private fun Bitmap.selectColor(matte: Int?, forRail: Boolean): CatalogColor {
    val weights = IntArray(24)
    val reds = IntArray(weights.size)
    val greens = IntArray(weights.size)
    val blues = IntArray(weights.size)
    val hsv = FloatArray(3)
    var chromatic = 0
    var visible = 0
    var best = 0
    val pixels = IntArray(width * height)
    getPixels(pixels, 0, width, 0, 0, width, height)
    for (pixel in pixels) {
        if (Color.alpha(pixel) < 128) continue
        if (matte != null && pixel.distanceTo(matte) <= 20) continue
        visible++
        Color.colorToHSV(pixel, hsv)
        // Saturation times value is chroma. Ignore dark shadows and faint tinted margins.
        val chroma = (hsv[1] * hsv[2] * 255).toInt()
        if (chroma < MIN_CHROMA) continue
        chromatic++
        val bin = ((hsv[0] + 7.5f) / 15f).toInt() % weights.size
        weights[bin] += chroma
        reds[bin] += Color.red(pixel) * chroma
        greens[bin] += Color.green(pixel) * chroma
        blues[bin] += Color.blue(pixel) * chroma
        if (weights[bin] > weights[best]) best = bin
    }
    // A tiny colored detail on otherwise monochrome artwork should not tint the whole tile.
    val weight = weights[best]
    if (weight <= visible * 4) return CatalogColor(dominantColor(matte))

    // Reuse the decoded pixels only when a small accent would otherwise win the rail.
    if (forRail && chromatic <= visible / 10) {
        val field = mutedField(pixels, matte, visible)
        if (field != null) return CatalogColor(field, mutedField = true)
    }
    return CatalogColor(Color.rgb(reds[best] / weight, greens[best] / weight, blues[best] / weight))
}

private const val FIELD_TOLERANCE = 15

/** Sample inside the rim, away from rounded corners. Require agreement on three sides. */
private fun Bitmap.mutedField(pixels: IntArray, matte: Int?, visible: Int): Int? {
    if (width < 10 || height < 10) return null
    fun eligible(pixel: Int) = Color.alpha(pixel) >= 128 &&
        (matte == null || pixel.distanceTo(matte) > 20)

    val samples = IntArray(20)
    for (i in 0 until 5) {
        val x = width * (i + 3) / 10
        val y = height * (i + 3) / 10
        samples[i] = pixels[width * (height / 10) + x]
        samples[i + 5] = pixels[width * (height * 9 / 10) + x]
        samples[i + 10] = pixels[width * y + width / 10]
        samples[i + 15] = pixels[width * y + width * 9 / 10]
    }

    // A channel median resists an outline or a symbol crossing one edge.
    if (samples.count { eligible(it) } < 9) return null
    val channels = IntArray(samples.size)
    fun median(shift: Int): Int {
        var count = 0
        for (pixel in samples) {
            if (eligible(pixel)) channels[count++] = (pixel ushr shift) and 255
        }
        channels.sort(0, count)
        return channels[count / 2]
    }
    val red = median(16)
    val green = median(8)
    val blue = median(0)
    val peak = maxOf(red, green, blue)
    // Keep colored logos on charcoal, gray or white, and the original saturated hues.
    if (peak < 96 || peak - minOf(red, green, blue) !in 12 until MIN_CHROMA) return null
    val center = Color.rgb(red, green, blue)
    fun matches(pixel: Int) = eligible(pixel) && pixel.distanceTo(center) <= FIELD_TOLERANCE
    var sides = 0
    for (start in samples.indices step 5) {
        var hits = 0
        for (i in start until start + 5) if (matches(samples[i])) hits++
        if (hits >= 3) sides++
    }
    if (sides < 3) return null

    // Average only matching pixels, never the logo or the entire gradient.
    var count = 0
    var r = 0
    var g = 0
    var b = 0
    for (pixel in pixels) {
        if (!matches(pixel)) continue
        count++
        r += Color.red(pixel)
        g += Color.green(pixel)
        b += Color.blue(pixel)
    }
    if (count * 5 < visible * 3) return null
    return Color.rgb(r / count, g / count, b / count)
}

/**
 * Look for a near-square field of color behind a separate symbol. A plain disk, a cutout,
 * or a black and white drawing on white should keep its original silhouette.
 */
private fun Bitmap.edgeColor(artwork: IconArtwork, matte: Int?): Int? {
    val box = artwork.solidBounds
    val side = maxOf(box.width(), box.height())
    if (side < 9 || minOf(box.width(), box.height()) < side * 0.9f) return null
    val color = artwork.dominantColor
    if (matte != null) {
        if (box.width() < width * 0.55f || box.height() < height * 0.55f) return null
        if (abs(box.centerX() - width / 2) > width / 12 ||
            abs(box.centerY() - height / 2) > height / 12
        ) return null
        if (color.distanceTo(Color.BLACK) <= 32 || color.distanceTo(Color.WHITE) <= 32) return null
    }

    // Sample three points near the middle of each edge and a 7 by 7 grid inside.
    val row = IntArray(box.width())
    var edges = 0
    var red = 0
    var green = 0
    var blue = 0
    var corners = 0
    var field = 0
    var symbol = 0
    for (y in 0..8) {
        val sourceY = box.top + (2 * y + 1) * box.height() / 18
        getPixels(row, 0, row.size, box.left, sourceY, row.size, 1)
        for (x in 0..8) {
            val pixel = row[(2 * x + 1) * box.width() / 18]
            val distance = pixel.distanceTo(color)
            val matches = Color.alpha(pixel) >= 224 && distance <= 28
            if (x in 1..7 && y in 1..7) {
                if (Color.alpha(pixel) < 224) return null
                if (matches) field++
                if (distance > 56) symbol++
            } else if (matches && (x in 3..5 || y in 3..5)) {
                edges++
                red += Color.red(pixel)
                green += Color.green(pixel)
                blue += Color.blue(pixel)
            } else if (matches && (x == 0 || x == 8) && (y == 0 || y == 8)) {
                corners++
            }
        }
    }
    if (edges < 8 || field < 24 || symbol < 2) return null
    // Keep a narrow outline around a square badge. A circle only leaves the corners empty.
    val inset = minOf(box.left, box.top, width - box.right, height - box.bottom)
    if (matte != null && corners >= 3 && inset in 1..side / 16) return null
    return Color.rgb(red / edges, green / edges, blue / edges)
}

/**
 * A flattened margin can surround a rounded gradient that fails the single-color test.
 * Only crop when a translucent transition separates the artwork from a wide, centered
 * matte. An opaque outline alone is ambiguous. Keep the original gradient and symbol.
 */
private fun Bitmap.gradientTile(artwork: IconArtwork, matte: Int): Bitmap? {
    val box = artwork.solidBounds
    val soft = artwork.softBounds ?: return null
    val side = box.width()
    if (width != height || side != box.height() || side < 32 || side < width * 0.70f) return null
    val insets = intArrayOf(box.top, width - box.right, height - box.bottom, box.left)
    if (insets.min() <= side / 16 || insets.max() - insets.min() > 2) return null
    if (artwork.opaquePixels < width * height * 0.90f || soft.isEmpty ||
        abs(soft.left - box.left) > 2 || abs(soft.right - box.right) > 2 ||
        abs(soft.top - box.top) > 2 || abs(soft.bottom - box.bottom) > 2
    ) return null

    // Read the crop area in one block instead of many individual getPixel() JNI
    // calls. The four outside samples at the bitmap edges keep using getPixel().
    val crop = Rect(box)
    val pixels = IntArray(side * side)
    getPixels(pixels, 0, side, box.left, box.top, side, side)

    fun pixelAt(x: Int, y: Int): Int {
        val px = x - box.left
        val py = y - box.top
        if (px < 0 || px >= side || py < 0 || py >= side) return getPixel(x, y)
        return pixels[py * side + px]
    }

    // Walk clockwise. Sample inside the artwork, away from antialiased edge pixels.
    fun sample(edge: Int, along: Int, depth: Int): Int = when (edge) {
        0 -> pixelAt(crop.left + along, crop.top + depth)
        1 -> pixelAt(crop.right - 1 - depth, crop.top + along)
        2 -> pixelAt(crop.right - 1 - along, crop.bottom - 1 - depth)
        else -> pixelAt(crop.left + depth, crop.bottom - 1 - along)
    }

    var trim = false
    for (edge in 0..3) {
        val outside = sample(edge, side / 2, -insets[edge])
        if (Color.alpha(outside) != 255 || outside.distanceTo(matte) > 8) return null
        val rim = sample(edge, side / 2, 0)
        if (Color.alpha(rim) < 255 || rim.distanceTo(sample(edge, side / 2, 1)) > 15) trim = true
    }
    // A downsampled source may blend a single row or column with the matte.
    if (trim) crop.inset(1, 1)
    val size = crop.width()
    val positions = intArrayOf(8, 23, 36, 50, 64, 77)
    val ring = IntArray(4 * positions.size)
    for (edge in 0..3) {
        for ((index, percent) in positions.withIndex()) {
            // The diagonal of the 29.17% view mask starts 8.54% in from each corner.
            val depth = if (index == 0) 8 else 3
            val pixel = sample(edge, size * percent / 100, size * depth / 100)
            if (Color.alpha(pixel) < 224 || pixel.distanceTo(matte) <= 32) return null
            ring[edge * positions.size + index] = pixel
        }
    }
    // Require gradual local changes and a meaningful overall change.
    var previous = ring.last()
    for (pixel in ring) {
        if (pixel.distanceTo(previous) > 24) return null
        previous = pixel
    }
    if (ring.none { it.distanceTo(ring.first()) > 32 }) return null

    var field = 0
    var symbol = 0
    for (y in 1..7) {
        for (x in 1..7) {
            val pixel = pixelAt(crop.left + size * x / 8, crop.top + size * y / 8)
            if (Color.alpha(pixel) < 224) return null
            val distance = ring.minOf { it.distanceTo(pixel) }
            if (distance <= 24) field++
            if (distance > 56) symbol++
        }
    }
    if (field < 24 || symbol < 2) return null
    return Bitmap.createBitmap(this, crop.left, crop.top, size, size)
}

/** Extend only the outer runs. Black or white details inside the artwork stay intact. */
private fun Bitmap.extendEdges(matte: Int, background: Int) {
    val row = IntArray(width)
    // Include antialiased pixels between the matte and the edge, avoiding a dark or light halo.
    val distance = background.distanceTo(matte)
    fun isMargin(pixel: Int): Boolean {
        val fromMatte = pixel.distanceTo(matte)
        return fromMatte < distance * 0.8f && fromMatte + pixel.distanceTo(background) <= distance + 20
    }
    for (y in 0 until height) {
        getPixels(row, 0, width, 0, y, width, 1)
        var left = 0
        var right = width - 1
        while (left < width && isMargin(row[left])) left++
        while (right >= left && isMargin(row[right])) right--
        if (left == 0 && right == width - 1) continue
        // Sample just inside the edge to continue a gradient without copying a blended rim.
        val start = row.getOrNull(left + 1)?.takeIf { it.distanceTo(background) <= 24 } ?: background
        val end = row.getOrNull(right - 1)?.takeIf { it.distanceTo(background) <= 24 } ?: background
        row.fill(start, 0, left)
        row.fill(end, right + 1, width)
        setPixels(row, 0, width, 0, y, width, 1)
    }
}

/** For a standalone glyph, shift the shade just enough to reach 3:1 contrast. */
private fun iconBackground(color: Int): Int {
    val target = if (ColorUtils.calculateContrast(color, Color.WHITE) >
        ColorUtils.calculateContrast(color, Color.BLACK)
    ) {
        Color.WHITE
    } else {
        Color.BLACK
    }
    val alpha = ColorUtils.calculateMinimumAlpha(target, color, 3f)
    return ColorUtils.compositeColors(ColorUtils.setAlphaComponent(target, alpha), color)
}
