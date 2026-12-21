package com.looker.droidify.ui.repository

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import androidx.core.graphics.ColorUtils
import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.R
import com.looker.droidify.databinding.RepositoryItemBinding
import com.looker.droidify.utility.common.extension.getColorFromAttr
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.google.android.material.R as MaterialR

@RunWith(RobolectricTestRunner::class)
class RepositorySyncColorTest {

    private val app = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `status text colors contrast with light and dark list surfaces`() {
        for (style in listOf(R.style.Theme_Main_Light, R.style.Theme_Main_Dark)) {
            val context = ContextThemeWrapper(app, style)
            val background = context.getColorFromAttr(
                MaterialR.attr.colorSurfaceContainerHighest,
            ).defaultColor
            for (status in RepositorySyncStatus.entries) {
                val color = RepositoriesAdapter.syncColor(context, status)
                assertTrue(
                    "style=$style status=$status",
                    ColorUtils.calculateContrast(color, background) >= 4.5,
                )
            }
        }
    }

    @Test
    fun `the list badge has a border and at most two lines`() {
        val context = ContextThemeWrapper(app, R.style.Theme_Main_Light)
        val binding = RepositoryItemBinding.inflate(LayoutInflater.from(context), null, false)

        assertTrue(binding.repositorySyncStatus.strokeWidth > 0)
        assertEquals(2, binding.repositorySyncText.maxLines)
    }
}
