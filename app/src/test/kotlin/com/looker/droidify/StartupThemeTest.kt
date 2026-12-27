package com.looker.droidify

import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.datastore.Settings
import com.looker.droidify.datastore.model.Theme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class StartupThemeTest {
    @Test
    fun `settings load before any activity subscribes and stay current`() = runTest {
        val settings = MutableStateFlow(Settings(theme = Theme.DARK, dynamicTheme = true))
        val themes = settings.startupTheme(backgroundScope)
        assertNull(themes.value)
        runCurrent()
        assertEquals(StartupTheme(Theme.DARK, true), themes.value)
        settings.value = Settings(theme = Theme.LIGHT)
        runCurrent()
        assertEquals(StartupTheme(Theme.LIGHT, false), themes.value)
    }

    @Test
    fun `an empty settings flow releases startup with the default theme`() = runTest {
        val themes = emptyFlow<Settings>().startupTheme(backgroundScope)
        runCurrent()
        assertEquals(StartupTheme(), themes.value)
    }

    @Test
    fun `first draw waits for matching views then stops gating later frames`() {
        val themes = MutableStateFlow<StartupTheme?>(null)
        val root = View(ApplicationProvider.getApplicationContext())
        root.awaitStartupTheme(themes, StartupTheme())
        // dispatchOnPreDraw returns true when drawing is cancelled.
        assertTrue(root.viewTreeObserver.dispatchOnPreDraw())
        themes.value = StartupTheme(Theme.DARK, true)
        assertTrue(root.viewTreeObserver.dispatchOnPreDraw())
        themes.value = StartupTheme()
        assertFalse(root.viewTreeObserver.dispatchOnPreDraw())
        themes.value = StartupTheme(Theme.LIGHT)
        assertFalse(root.viewTreeObserver.dispatchOnPreDraw())
    }
}
