package com.looker.droidify.ui.appDetail

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.View.MeasureSpec
import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.R
import com.looker.droidify.databinding.InstallButtonBinding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
class InstallButtonLayoutTest {
    @Test
    fun `a multiline update stays inside the row and matches the uninstall button height`() {
        val context = ContextThemeWrapper(
            ApplicationProvider.getApplicationContext<Context>(),
            R.style.Theme_Main_Light,
        )
        val binding = InstallButtonBinding.inflate(LayoutInflater.from(context))
        val width = (320 * context.resources.displayMetrics.density).roundToInt()
        val row = binding.installedActions
        row.visibility = View.VISIBLE
        val update = binding.installedAction
        // Force the line break independently of the test device's font metrics.
        update.text = "Update\n4.5.24.1-ose"
        update.textSize = 22f
        binding.root.measure(
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
        )
        binding.root.layout(0, 0, width, binding.root.measuredHeight)

        assertTrue(update.lineCount >= 2)
        assertTrue(row.height > 0)
        for (button in listOf(update, binding.uninstall)) {
            assertEquals(0, button.top)
            assertEquals(row.height, button.bottom)
        }
    }
}
