package com.looker.droidify.compose.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class AmoledColorSchemeTest {

    private val dark = darkColorScheme(
        background = Color(0xFF111111),
        surface = Color(0xFF222222),
        surfaceContainerLowest = Color(0xFF333333),
        surfaceContainer = Color(0xFF444444),
        primary = Color(0xFF555555),
    )

    @Test
    fun `static colors blacken only the background, as Theme_Main_Amoled`() {
        val amoled = dark.withAmoled(dynamic = false)
        assertEquals(Color.Black, amoled.background)
        assertEquals(dark.surface, amoled.surface)
        assertEquals(dark.surfaceContainerLowest, amoled.surfaceContainerLowest)
        assertEquals(dark.primary, amoled.primary)
    }

    @Test
    fun `dynamic colors also blacken the surfaces, as ThemeOverlay_Main_Amoled`() {
        val amoled = dark.withAmoled(dynamic = true)
        assertEquals(Color.Black, amoled.background)
        assertEquals(Color.Black, amoled.surface)
        assertEquals(Color.Black, amoled.surfaceContainerLowest)
        assertEquals(dark.surfaceContainer, amoled.surfaceContainer)
        assertEquals(dark.primary, amoled.primary)
    }
}
