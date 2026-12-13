package com.looker.droidify.datastore.extension

import android.content.res.Configuration
import com.looker.droidify.R
import com.looker.droidify.datastore.model.Theme
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Characterization of the theme choice before the Expressive redesign: the style each stored
 * theme selects, with and without dynamic color, by day and by night.
 */
@RunWith(RobolectricTestRunner::class)
class ThemeResolutionTest {

    private fun config(night: Boolean) = Configuration().apply {
        uiMode = Configuration.UI_MODE_TYPE_NORMAL or
            if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
    }

    private val staticStyles = mapOf(
        (Theme.SYSTEM to false) to R.style.Theme_Main_Light,
        (Theme.SYSTEM to true) to R.style.Theme_Main_Dark,
        (Theme.SYSTEM_BLACK to false) to R.style.Theme_Main_Light,
        (Theme.SYSTEM_BLACK to true) to R.style.Theme_Main_Amoled,
        (Theme.LIGHT to false) to R.style.Theme_Main_Light,
        (Theme.LIGHT to true) to R.style.Theme_Main_Light,
        (Theme.DARK to false) to R.style.Theme_Main_Dark,
        (Theme.DARK to true) to R.style.Theme_Main_Dark,
        (Theme.AMOLED to false) to R.style.Theme_Main_Amoled,
        (Theme.AMOLED to true) to R.style.Theme_Main_Amoled,
    )

    private val dynamicStyles = mapOf(
        (Theme.SYSTEM to false) to R.style.Theme_Main_DynamicLight,
        (Theme.SYSTEM to true) to R.style.Theme_Main_DynamicDark,
        (Theme.SYSTEM_BLACK to false) to R.style.Theme_Main_DynamicLight,
        (Theme.SYSTEM_BLACK to true) to R.style.Theme_Main_DynamicAmoled,
        (Theme.LIGHT to false) to R.style.Theme_Main_DynamicLight,
        (Theme.LIGHT to true) to R.style.Theme_Main_DynamicLight,
        (Theme.DARK to false) to R.style.Theme_Main_DynamicDark,
        (Theme.DARK to true) to R.style.Theme_Main_DynamicDark,
        (Theme.AMOLED to false) to R.style.Theme_Main_DynamicAmoled,
        (Theme.AMOLED to true) to R.style.Theme_Main_DynamicAmoled,
    )

    private fun assertStyles(expected: Map<Pair<Theme, Boolean>, Int>, dynamicTheme: Boolean) {
        assertEquals(Theme.entries.size * 2, expected.size)
        for ((key, style) in expected) {
            val (theme, night) = key
            assertEquals(
                "theme=$theme night=$night dynamic=$dynamicTheme",
                style,
                config(night).getThemeRes(theme, dynamicTheme),
            )
        }
    }

    @Test
    fun `static styles without dynamic color`() {
        assertStyles(staticStyles, dynamicTheme = false)
    }

    @Test
    @Config(sdk = [34])
    fun `dynamic styles from Android 12`() {
        assertStyles(dynamicStyles, dynamicTheme = true)
    }

    @Test
    @Config(sdk = [30])
    fun `dynamic color is ignored before Android 12`() {
        assertStyles(staticStyles, dynamicTheme = true)
    }

    @Test
    fun `dark and black themes by day and by night`() {
        for (night in listOf(false, true)) {
            val configuration = config(night)
            assertEquals(false, configuration.isDarkTheme(Theme.LIGHT))
            assertEquals(true, configuration.isDarkTheme(Theme.DARK))
            assertEquals(true, configuration.isDarkTheme(Theme.AMOLED))
            assertEquals(night, configuration.isDarkTheme(Theme.SYSTEM))
            assertEquals(night, configuration.isDarkTheme(Theme.SYSTEM_BLACK))

            assertEquals(false, configuration.isAmoledTheme(Theme.LIGHT))
            assertEquals(false, configuration.isAmoledTheme(Theme.DARK))
            assertEquals(false, configuration.isAmoledTheme(Theme.SYSTEM))
            assertEquals(true, configuration.isAmoledTheme(Theme.AMOLED))
            assertEquals(night, configuration.isAmoledTheme(Theme.SYSTEM_BLACK))
        }
    }
}
