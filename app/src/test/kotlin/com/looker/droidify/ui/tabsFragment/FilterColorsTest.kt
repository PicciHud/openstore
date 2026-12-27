package com.looker.droidify.ui.tabsFragment

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import androidx.core.graphics.ColorUtils
import androidx.test.core.app.ApplicationProvider
import com.google.android.material.R as MaterialR
import com.looker.droidify.R
import com.looker.droidify.databinding.FilterChipBinding
import com.looker.droidify.model.CategoryGroup
import com.looker.droidify.utility.common.extension.getColorFromAttr
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FilterColorsTest {
    @Test
    fun `categories and repositories have distinct pastels and contrasting inks`() {
        val groups = CategoryGroup.entries.map { FilterColors.forGroup(it) }
        val repositories = List(1000) { FilterColors.forRepository(it) }
        val colors = groups + repositories
        assertEquals(colors.size, colors.map { it.pastel }.distinct().size)
        assertEquals(colors.size, colors.map { it.dark }.distinct().size)
        val hsl = FloatArray(3)
        for (pair in colors) {
            ColorUtils.colorToHSL(pair.pastel, hsl)
            assertTrue(pair.toString(), hsl[2] in 0.75f..0.85f)
            assertTrue(pair.toString(), ColorUtils.calculateContrast(pair.pastel, pair.dark) >= 4.5)
            assertTrue(pair.toString(), ColorUtils.calculateContrast(pair.dark, pair.pastel) >= 4.5)
        }
    }

    @Test
    fun `filter chips use theme colors when checked and restore neutral colors when reused`() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        for (style in listOf(R.style.Theme_Main_Light, R.style.Theme_Main_Dark)) {
            val context = ContextThemeWrapper(app, style)
            val chip = FilterChipBinding.inflate(LayoutInflater.from(context)).choice
            fun color(attr: Int) = context.getColorFromAttr(attr).defaultColor

            for (checked in listOf(false, true, false)) {
                chip.isChecked = checked
                val fill = requireNotNull(chip.backgroundTintList).getColorForState(chip.drawableState, 0)
                val text = chip.currentTextColor
                val expectedFill = if (checked) MaterialR.attr.colorPrimaryContainer
                    else MaterialR.attr.colorSurfaceContainerHighest
                val expectedText = if (checked) MaterialR.attr.colorOnPrimaryContainer
                    else MaterialR.attr.colorOnSurface
                assertEquals(color(expectedFill), fill)
                assertEquals(color(expectedText), text)
                assertTrue(ColorUtils.calculateContrast(text, fill) >= 4.5)
            }
            assertEquals(color(androidx.appcompat.R.attr.colorPrimary), chip.strokeColor?.defaultColor)
        }
    }
}
