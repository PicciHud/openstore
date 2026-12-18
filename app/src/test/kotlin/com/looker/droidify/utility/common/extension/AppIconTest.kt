package com.looker.droidify.utility.common.extension

import android.content.Context
import android.graphics.Color
import android.view.ContextThemeWrapper
import android.widget.ImageView
import androidx.core.graphics.drawable.toBitmap
import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.R
import com.looker.droidify.database.testProduct
import com.looker.droidify.model.Repository
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import com.google.android.material.R as MaterialR

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppIconTest {
    private val app = ApplicationProvider.getApplicationContext<Context>()
    private val item = testProduct(1L, "example.app", emptyList()).item()

    @Test
    fun `missing artwork uses the current theme and the eyes show the background`() {
        val repository = Repository.newRepository("https://example.org/repo", "", "")
        for (theme in listOf(R.style.Theme_Main_Light, R.style.Theme_Main_Dark)) {
            val context = ContextThemeWrapper(app, theme)
            val view = ImageView(context)
            view.loadAppIcon(item, repository)

            val bitmap = requireNotNull(view.drawable).toBitmap(48, 48)
            val background = context.getColorFromAttr(MaterialR.attr.colorPrimaryContainer).defaultColor
            val glyph = context.getColorFromAttr(MaterialR.attr.colorOnPrimaryContainer).defaultColor
            assertEquals(Color.TRANSPARENT, bitmap.getPixel(0, 0))
            assertEquals(background, bitmap.getPixel(24, 6))
            assertEquals(glyph, bitmap.getPixel(24, 24))
            assertEquals(background, bitmap.getPixel(17, 24))
            assertEquals(background, bitmap.getPixel(30, 24))
        }
    }

    @Test
    fun `a missing repository replaces the previous row's icon`() {
        val context = ContextThemeWrapper(app, R.style.Theme_Main_Light)
        val view = ImageView(context)
        view.setImageResource(android.R.drawable.ic_delete)
        view.loadAppIcon(item.copy(icon = "icon.png"), null)

        val glyph = context.getColorFromAttr(MaterialR.attr.colorOnPrimaryContainer).defaultColor
        val bitmap = requireNotNull(view.drawable).toBitmap(48, 48)
        assertEquals(glyph, bitmap.getPixel(24, 24))
    }
}
