package com.looker.droidify.compose.theme

import android.content.Context
import android.content.res.Configuration
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.R
import com.looker.droidify.databinding.NewAppTileBinding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.google.android.material.R as MaterialR

@RunWith(RobolectricTestRunner::class)
class TypographyTest {
    @Test
    fun `settings distinguish headings, labels and descriptions in the same family`() {
        val family = Typography.titleLarge.fontFamily
        assertNotNull(family)
        assertEquals(family, Typography.bodyMedium.fontFamily)
        assertEquals(family, Typography.labelMedium.fontFamily)
        assertEquals(family, settingTitle.fontFamily)
        assertEquals(FontWeight.SemiBold, Typography.titleLarge.fontWeight)
        assertEquals(FontWeight.SemiBold, settingTitle.fontWeight)
        assertEquals(FontWeight.Medium, Typography.labelMedium.fontWeight)
        assertEquals(FontWeight.Normal, Typography.bodyMedium.fontWeight)
        assertEquals(Typography.bodyLarge.fontSize, settingTitle.fontSize)
    }

    @Test
    fun `both themes resolve the same bundled fonts for catalog text`() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        for (theme in listOf(R.style.Theme_Main_Light, R.style.Theme_Main_Dark)) {
            val context = ContextThemeWrapper(app, theme)
            fun font(style: Int): Int {
                val attrs = context.obtainStyledAttributes(style, intArrayOf(android.R.attr.fontFamily))
                return try {
                    attrs.getResourceId(0, 0)
                } finally {
                    attrs.recycle()
                }
            }

            fun appearance(attr: Int): Int {
                val value = TypedValue()
                check(context.theme.resolveAttribute(attr, value, true))
                return value.resourceId
            }

            assertEquals(R.font.nunito_regular, font(appearance(MaterialR.attr.textAppearanceBodyMedium)))
            assertEquals(R.font.nunito_medium, font(appearance(MaterialR.attr.textAppearanceLabelMedium)))
            assertEquals(R.font.nunito_semibold, font(appearance(MaterialR.attr.textAppearanceTitleLarge)))
            assertEquals(R.font.nunito_semibold, font(appearance(MaterialR.attr.textAppearanceLabelLarge)))
            assertEquals(R.font.nunito_bold, font(R.style.TextAppearance_OpenStore_Name))
            assertEquals(R.font.nunito_bold, font(R.style.TextAppearance_OpenStore_Name_Detail))
        }
    }

    @Test
    fun `settings use Material sizes and catalog names keep their own scale`() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val large = app.createConfigurationContext(Configuration().apply { fontScale = 1.6f })
        for (theme in listOf(R.style.Theme_Main_Light, R.style.Theme_Main_Dark)) {
            val context = ContextThemeWrapper(large, theme)
            val tile = NewAppTileBinding.inflate(LayoutInflater.from(context))
            assertEquals(16.sp, Typography.bodyLarge.fontSize)
            assertEquals(14.sp, Typography.bodyMedium.fontSize)

            fun pixels(sp: Float) = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, sp, context.resources.displayMetrics,
            )
            assertEquals(pixels(14f), tile.name.textSize, 1f)
            assertEquals(pixels(13f), tile.summary.textSize, 1f)
        }
    }
}
