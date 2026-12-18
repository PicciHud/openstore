package com.looker.droidify.compose.theme

import android.content.Context
import android.content.res.Configuration
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.R
import com.looker.droidify.databinding.NewAppTileBinding
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TypographyTest {
    @Test
    fun `catalog and settings share scalable text in both themes`() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val large = app.createConfigurationContext(Configuration().apply { fontScale = 1.6f })
        for (theme in listOf(R.style.Theme_Main_Light, R.style.Theme_Main_Dark)) {
            val context = ContextThemeWrapper(large, theme)
            val tile = NewAppTileBinding.inflate(LayoutInflater.from(context))
            val type = context.openStoreTypography()
            assertEquals(14.sp, type.titleMedium.fontSize)
            assertEquals(FontWeight.Bold, type.titleMedium.fontWeight)
            assertEquals(13.sp, type.bodyMedium.fontSize)
            assertEquals(600, type.labelLarge.fontWeight?.weight)
            assertEquals(19.sp, type.titleLarge.fontSize)
            assertEquals((-0.044f).em, type.displaySmall.letterSpacing)

            fun pixels(sp: Float) = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, sp, context.resources.displayMetrics,
            )
            assertEquals(pixels(type.titleMedium.fontSize.value), tile.name.textSize, 1f)
            assertEquals(pixels(type.bodyMedium.fontSize.value), tile.summary.textSize, 1f)
        }
    }
}
