package com.looker.droidify.compose.theme

import android.content.Context
import android.content.res.Configuration
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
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
