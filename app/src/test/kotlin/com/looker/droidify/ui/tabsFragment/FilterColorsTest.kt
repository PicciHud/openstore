package com.looker.droidify.ui.tabsFragment

import android.content.Context
import android.view.ContextThemeWrapper
import androidx.core.graphics.ColorUtils
import androidx.test.core.app.ApplicationProvider
import com.google.android.material.R as MaterialR
import com.looker.droidify.R
import com.looker.droidify.utility.common.extension.getColorFromAttr
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FilterColorsTest {
    @Test
    fun `selected choices meet AA in both directions`() {
        for (pair in FilterColors.entries) {
            assertTrue(pair.name, ColorUtils.calculateContrast(pair.pastel, pair.dark) >= 4.5)
            assertTrue(pair.name, ColorUtils.calculateContrast(pair.dark, pair.pastel) >= 4.5)
        }
    }

    @Test
    fun `neutral choices meet AA in both fallback themes`() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        for (style in listOf(R.style.Theme_Main_Light, R.style.Theme_Main_Dark)) {
            val context = ContextThemeWrapper(app, style)
            val text = context.getColorFromAttr(MaterialR.attr.colorOnSurface).defaultColor
            val surface = context.getColorFromAttr(MaterialR.attr.colorSurfaceContainerHighest).defaultColor
            assertTrue(ColorUtils.calculateContrast(text, surface) >= 4.5)
        }
    }
}
