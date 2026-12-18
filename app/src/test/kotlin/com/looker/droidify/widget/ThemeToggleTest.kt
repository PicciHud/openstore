package com.looker.droidify.widget

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.View.MeasureSpec
import androidx.test.core.app.ApplicationProvider
import com.google.android.material.appbar.MaterialToolbar
import com.looker.droidify.R
import com.looker.droidify.datastore.extension.getThemeRes
import com.looker.droidify.datastore.model.Theme
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
class ThemeToggleTest {
    @Test
    @Config(qualifiers = "notnight")
    fun `on a light system the action respects an explicit dark theme`() {
        checkToggle(Theme.SYSTEM, Theme.DARK)
        checkToggle(Theme.LIGHT, Theme.DARK)
        checkToggle(Theme.DARK, Theme.LIGHT)
    }

    @Test
    @Config(qualifiers = "night")
    fun `on a dark system the action respects an explicit light theme`() {
        checkToggle(Theme.SYSTEM, Theme.LIGHT)
        checkToggle(Theme.DARK, Theme.LIGHT)
        checkToggle(Theme.LIGHT, Theme.DARK)
    }

    private fun checkToggle(preference: Theme, expected: Theme) {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val description = if (expected == Theme.DARK) {
            R.string.switch_to_dark_theme
        } else {
            R.string.switch_to_light_theme
        }
        for (dynamic in listOf(false, true)) {
            val style = app.resources.configuration.getThemeRes(preference, dynamic)
            val context = ContextThemeWrapper(app, style)
            val toolbar = MaterialToolbar(context)
            var selected: Theme? = null
            val button = requireNotNull(toolbar.addThemeToggle { selected = it }.actionView)
            fun px(dp: Int) = (dp * context.resources.displayMetrics.density).roundToInt()
            toolbar.measure(
                MeasureSpec.makeMeasureSpec(px(320), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(px(64), MeasureSpec.EXACTLY),
            )
            assertEquals(px(48), button.measuredWidth)
            assertEquals(px(48), button.measuredHeight)
            assertEquals(context.getString(description), button.contentDescription)
            button.performClick()
            assertEquals("preference=$preference dynamic=$dynamic", expected, selected)
        }
    }
}
