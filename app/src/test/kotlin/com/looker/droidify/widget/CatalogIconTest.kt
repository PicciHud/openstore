package com.looker.droidify.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import coil3.size.Size
import android.graphics.LinearGradient
import android.graphics.Shader
import com.google.android.material.imageview.ShapeableImageView
import com.looker.droidify.R
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CatalogIconTest {
    @Test
    fun `rail prefers a colored symbol on charcoal but ignores isolated specks`() {
        val bitmap = createBitmap(48, 48).apply { eraseColor(Color.rgb(20, 19, 26)) }
        val violet = Color.rgb(135, 49, 233)
        bitmap.setPixel(4, 4, violet)
        assertEquals(CatalogColor(Color.rgb(20, 19, 26)), bitmap.catalogColor())
        Canvas(bitmap).drawRect(12f, 12f, 36f, 36f, Paint().apply { color = violet })
        assertEquals(CatalogColor(violet), bitmap.catalogColor())
    }

    /** Synthetic palette fixtures keep the regression independent of repository artwork. */
    private fun tile(side: Int = 100, pixel: (Int, Int) -> Int): Bitmap {
        val pixels = IntArray(side * side) { pixel(it % side, it / side) }
        return createBitmap(side, side).apply { setPixels(pixels, 0, side, 0, 0, side, side) }
    }

    @Test
    fun `S File Encryptor keeps the blue gray field instead of the yellow key only on the rail`() {
        val field = Color.rgb(171, 190, 188)
        val key = Color.rgb(220, 172, 4)
        val lock = Color.rgb(82, 91, 93)
        for (size in listOf(46, 92, 128, 184)) {
            val icon = tile(size) { x, y ->
                val u = x * 100 / size
                val v = y * 100 / size
                when {
                    u in 60..79 && v in 55..79 -> key
                    u in 20..54 && v in 25..74 -> lock
                    else -> field
                }
            }
            assertEquals(key, icon.representativeColor(null))
            assertEquals(CatalogColor(field, mutedField = true), icon.catalogColor())
            assertEquals(key, icon.representativeColor(null))
        }
    }

    @Test
    fun `FeatherTranscript Focus Fence and Scottish Tides retain the original hue selection`() {
        val green = Color.rgb(77, 176, 82)
        val forest = Color.rgb(27, 96, 32)
        val navy = Color.rgb(13, 47, 74)
        val teal = Color.rgb(18, 112, 112)
        for (field in listOf(green, forest)) {
            val icon = tile { x, y -> if (x in 40..59 && y in 25..74) Color.WHITE else field }
            assertEquals(CatalogColor(field), icon.catalogColor())
        }
        val coast = tile { _, y -> if (y < 70) navy else teal }
        assertEquals(CatalogColor(navy), coast.catalogColor())
    }

    @Test
    fun `the rail preserves accents on neutral or dark backgrounds and large colorful logos`() {
        val accent = Color.rgb(245, 130, 0)
        val field = Color.rgb(171, 190, 188)
        for (background in listOf(Color.GRAY, Color.rgb(5, 12, 28), field)) {
            val size = if (background == field) 35 else 20
            val icon = tile { x, y -> if (x < size && y < size) accent else background }
            assertEquals(CatalogColor(accent), icon.catalogColor())
        }
    }

    @Test
    fun `a muted field needs both broad coverage and consistent edges`() {
        val field = Color.rgb(171, 190, 188)
        val accent = Color.YELLOW
        val interior = tile { x, y ->
            when {
                x in 40..59 && y in 40..59 -> accent
                x in 12..87 && y in 12..87 -> field
                else -> Color.GRAY
            }
        }
        val rim = tile { x, y ->
            when {
                x in 40..59 && y in 40..59 -> accent
                x in 15..84 && y in 15..84 -> Color.GRAY
                else -> field
            }
        }
        assertEquals(CatalogColor(accent), interior.catalogColor())
        assertEquals(CatalogColor(accent), rim.catalogColor())
    }

    @Test
    fun `the rail ignores transparent padding and thin neutral borders on a soft gradient`() {
        for (border in listOf(Color.TRANSPARENT, Color.BLACK, Color.WHITE)) {
            val icon = tile { x, y ->
                when {
                    x !in 3..96 || y !in 3..96 -> border
                    x in 40..59 && y in 40..59 -> Color.YELLOW
                    else -> Color.rgb(166 + x / 10, 190, 188)
                }
            }
            assertEquals(CatalogColor(Color.rgb(170, 190, 188), mutedField = true), icon.catalogColor())
        }
    }

    private suspend fun frame(input: Bitmap) = CatalogIconTransformation.transform(input, Size(100, 100))

    private suspend fun frame(input: Bitmap, side: Int) =
        CatalogIconTransformation.transform(input, Size(side, side))

    /** A rounded icon over transparency with a gradient: the background fill is visible. */
    private fun gradientRoundedIcon(): Bitmap {
        val size = 200
        val input = createBitmap(size, size)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                size.toFloat(),
                size.toFloat(),
                Color.RED,
                Color.BLUE,
                Shader.TileMode.CLAMP,
            )
        }
        Canvas(input).drawRoundRect(20f, 20f, 180f, 180f, 24f, 24f, paint)
        return input
    }

    @Test
    fun `one icon paints the same background at every requested size`() = runTest {
        val source = gradientRoundedIcon()

        val listTile = frame(source, 56)
        val detailTile = frame(source, 72)

        assertEquals(listTile.getPixel(0, 0), detailTile.getPixel(0, 0))
    }

    @Test
    fun `icons decoded at the list and the detail size agree on the background`() = runTest {
        val source = gradientRoundedIcon()
        val listDecode = Bitmap.createScaledBitmap(source, 56, 56, true)
        val detailDecode = Bitmap.createScaledBitmap(source, 72, 72, true)

        val listBackground = frame(listDecode, 56).getPixel(0, 0)
        val detailBackground = frame(detailDecode, 72).getPixel(0, 0)

        val distance = maxOf(
            abs(Color.red(listBackground) - Color.red(detailBackground)),
            abs(Color.green(listBackground) - Color.green(detailBackground)),
            abs(Color.blue(listBackground) - Color.blue(detailBackground)),
        )
        assertTrue("background distance $distance", distance <= 12)
    }

    @Test
    fun `the representative color is the chromatic content, not the neutral bulk`() {
        val input = createBitmap(100, 100).apply { eraseColor(Color.rgb(90, 90, 90)) }
        Canvas(input).drawCircle(50f, 50f, 30f, Paint().apply { color = Color.rgb(67, 160, 71) })

        val color = input.representativeColor(null)

        assertTrue(Color.green(color) > Color.red(color))
        assertTrue(Color.green(color) > Color.blue(color))
    }

    @Test
    fun `a tiny chromatic detail keeps the plain dominant color`() {
        val input = createBitmap(100, 100).apply { eraseColor(Color.rgb(90, 90, 90)) }
        Canvas(input).drawPoint(50f, 50f, Paint().apply { color = Color.rgb(67, 160, 71) })

        assertEquals(Color.rgb(90, 90, 90), input.representativeColor(null))
    }

    @Test
    fun `a tiny colored detail does not tint a charcoal tile`() = runTest {
        val input = createBitmap(100, 100)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(20, 19, 26) }
        with(Canvas(input)) {
            drawRoundRect(10f, 10f, 90f, 90f, 10f, 10f, paint)
            drawPoint(50f, 50f, Paint().apply { color = Color.rgb(135, 49, 233) })
        }

        val background = frame(input).getPixel(0, 0)

        assertTrue(abs(Color.red(background) - Color.blue(background)) < 30)
    }

    @Test
    fun `solid squares fill the view without a second bitmap`() = runTest {
        val bitmap = createBitmap(48, 48).apply { eraseColor(Color.RED) }
        assertSame(bitmap, frame(bitmap))
    }

    @Test
    fun `a coloured tile with a soft shadow keeps its own background`() = runTest {
        val input = createBitmap(100, 100)
        val navy = Color.rgb(44, 45, 65)
        val paint = Paint().apply { color = Color.argb(50, 0, 0, 0) }
        with(Canvas(input)) {
            drawRoundRect(6f, 6f, 94f, 96f, 10f, 10f, paint)
            paint.color = navy
            drawRoundRect(10f, 10f, 90f, 90f, 8f, 8f, paint)
            paint.color = Color.CYAN
            drawCircle(50f, 50f, 12f, paint)
        }
        val result = frame(input)
        assertEquals(navy, result.getPixel(1, 50))
        assertEquals(navy, result.getPixel(50, 97))
        assertEquals(Color.CYAN, result.getPixel(50, 50))
    }

    @Test
    fun `a coloured circle extends into neutral corners without erasing a matching symbol`() = runTest {
        for (matte in listOf(Color.BLACK, Color.WHITE)) {
            val input = createBitmap(100, 100).apply { eraseColor(matte) }
            val teal = Color.rgb(15, 105, 98)
            val paint = Paint().apply { color = teal }
            with(Canvas(input)) {
                drawCircle(50f, 50f, 50f, paint)
                paint.color = matte
                drawRect(42f, 30f, 58f, 70f, paint)
            }
            input.setHasAlpha(false)
            val result = frame(input)
            assertEquals(teal, result.getPixel(10, 15))
            assertEquals(teal, result.getPixel(89, 84))
            assertEquals(matte, result.getPixel(50, 50))
            assertEquals(matte, input.getPixel(10, 15))
        }
    }

    @Test
    fun `wide black padding around a coloured tile is removed but its lettering remains`() = runTest {
        val input = createBitmap(100, 100).apply { eraseColor(Color.BLACK) }
        val green = Color.rgb(38, 166, 154)
        val paint = Paint().apply { color = green }
        with(Canvas(input)) {
            drawRect(17f, 17f, 83f, 83f, paint)
            paint.color = Color.BLACK
            drawRect(30f, 45f, 70f, 55f, paint)
        }
        val result = frame(input)
        assertEquals(green, result.getPixel(50, 3))
        assertEquals(Color.BLACK, result.getPixel(50, 50))
    }

    /** A rounded gradient on opaque padding, with a partially transparent seam like Mindwtr. */
    private fun framedGradient(
        matte: Int = Color.BLACK,
        inset: Int = 10,
        seam: Boolean = true,
        split: Boolean = false,
    ) = tile(128) { x, y ->
        val dx = maxOf(0, inset + 20 - x, x - (107 - inset))
        val dy = maxOf(0, inset + 20 - y, y - (107 - inset))
        val radiusSquared = dx * dx + dy * dy
        val gradient = Color.rgb(55, 190 - y, 238)
        when {
            radiusSquared > 21 * 21 -> matte
            radiusSquared > 20 * 20 -> if (seam) ColorUtils.setAlphaComponent(gradient, 64) else matte
            x in 47..63 && y in 47..80 -> Color.BLACK
            x in 64..80 && y in 47..80 -> Color.WHITE
            split -> if (y < 64) Color.BLUE else Color.RED
            else -> gradient
        }
    }

    @Test
    fun `Mindwtr style padding is removed without repainting the gradient or internal details`() = runTest {
        for (matte in listOf(Color.BLACK, Color.WHITE)) {
            val source = framedGradient(matte)
            for (requested in listOf(46, 56, 72, 144)) {
                val result = frame(source, requested)
                assertEquals(108, result.width)
                assertEquals(108, result.height)
                val original = IntArray(108 * 108)
                val actual = IntArray(original.size)
                source.getPixels(original, 0, 108, 10, 10, 108, 108)
                result.getPixels(actual, 0, 108, 0, 0, 108, 108)
                assertTrue(original.contentEquals(actual))
                assertEquals(Color.rgb(55, 180, 238), result.getPixel(54, 0))
                assertEquals(Color.rgb(55, 73, 238), result.getPixel(54, 107))
                assertEquals(matte, source.getPixel(0, 64))
            }
        }
    }

    @Test
    fun `a blended rim loses only one extra pixel on each side`() = runTest {
        val source = framedGradient()
        for (x in 30..97) source.setPixel(x, 10, Color.rgb(28, 90, 119))
        val result = frame(source)
        assertEquals(106, result.width)
        assertEquals(106, result.height)
        assertEquals(source.getPixel(64, 11), result.getPixel(53, 0))
        assertEquals(source.getPixel(64, 116), result.getPixel(53, 105))
    }

    @Test
    fun `opaque frames narrow outlines and abrupt color changes keep their margins`() = runTest {
        for (source in listOf(
            framedGradient(seam = false),
            framedGradient(inset = 4),
            framedGradient(split = true),
        )) {
            val result = frame(source, 128)
            assertEquals(128, result.width)
            assertEquals(Color.BLACK, result.getPixel(1, 64))
        }
    }

    @Test
    fun `a plain symbol on a neutral background does not lose its outline`() = runTest {
        for (symbol in listOf(Color.BLACK, Color.BLUE)) {
            val input = createBitmap(100, 100).apply { eraseColor(Color.WHITE) }
            Canvas(input).drawCircle(50f, 50f, 40f, Paint().apply { color = symbol })
            assertSame(input, frame(input))
        }
    }

    @Test
    fun `a thin black outline around a square badge stays intact`() = runTest {
        val input = createBitmap(100, 100).apply { eraseColor(Color.BLACK) }
        val paint = Paint().apply { color = Color.BLUE }
        with(Canvas(input)) {
            drawRect(3f, 3f, 97f, 97f, paint)
            paint.color = Color.WHITE
            drawCircle(50f, 50f, 16f, paint)
        }
        assertSame(input, frame(input))
    }

    @Test
    fun `uneven transparent padding is removed and a wide logo keeps its proportions`() = runTest {
        val input = createBitmap(60, 60)
        Canvas(input).drawRect(4f, 10f, 44f, 30f, Paint().apply { color = Color.BLUE })
        val result = frame(input)
        val background = result.getPixel(0, 0)
        assertEquals(100, result.width)
        assertEquals(100, result.height)
        assertEquals(Color.BLUE, result.getPixel(12, 50))
        assertEquals(Color.BLUE, result.getPixel(87, 50))
        assertEquals(Color.BLUE, result.getPixel(50, 32))
        assertEquals(background, result.getPixel(50, 26))
        assertEquals(background, result.getPixel(50, 73))
        assertTrue(Color.blue(background) > Color.red(background))
    }

    @Test
    fun `round light and dark logos stay visible on an opaque background`() = runTest {
        for (logo in listOf(Color.WHITE, Color.BLACK)) {
            val input = createBitmap(48, 48)
            Canvas(input).drawCircle(24f, 24f, 24f, Paint().apply { color = logo })
            val result = frame(input)
            val background = result.getPixel(50, 2)
            assertEquals(255, Color.alpha(background))
            val contrast = ColorUtils.calculateContrast(logo, background)
            assertTrue(contrast in 3.0..3.2)
            assertEquals(logo, result.getPixel(50, 50))
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun `a fully transparent image fails the request so Coil can use the fallback`() = runTest {
        frame(createBitmap(24, 24))
    }

    @Test
    fun `list and detail icons use the fallback corner ratio at their own sizes`() {
        val context = ContextThemeWrapper(
            ApplicationProvider.getApplicationContext<Context>(),
            R.style.Theme_Main_Light,
        )
        fun checkIcon(layout: Int, id: Int, dp: Int) {
            val row = LayoutInflater.from(context).inflate(layout, null)
            val view = requireNotNull(row.findViewById<ShapeableImageView>(id))
            val size = (dp * context.resources.displayMetrics.density).roundToInt()
            assertEquals(size, view.layoutParams.width)
            assertEquals(size, view.layoutParams.height)
            val corner = view.shapeAppearanceModel.topLeftCornerSize
            assertEquals(14f, corner.getCornerSize(RectF(0f, 0f, 48f, 48f)), 0.01f)
        }
        checkIcon(R.layout.product_item, R.id.icon, 56)
        checkIcon(R.layout.update_item, R.id.icon, 56)
        checkIcon(R.layout.repository_item, R.id.repository_icon, 56)
        checkIcon(R.layout.app_detail_header, R.id.app_icon, 72)
    }
}
