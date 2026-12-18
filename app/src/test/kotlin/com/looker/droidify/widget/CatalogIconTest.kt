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
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CatalogIconTest {
    private suspend fun frame(input: Bitmap) = CatalogIconTransformation.transform(input, Size(100, 100))

    @Test
    fun `solid squares fill the view without a second bitmap`() = runTest {
        val bitmap = createBitmap(48, 48).apply { eraseColor(Color.RED) }
        assertSame(bitmap, frame(bitmap))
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
            assertTrue(ColorUtils.calculateContrast(logo, background) >= 3)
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
