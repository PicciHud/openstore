package com.looker.droidify.widget

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.PI

class ScallopDrawableTest {

    @Test
    fun `lobes reach the full radius and the valleys are depth deep`() {
        assertEquals(1.0, scallopRadius(0.0, 9, 0.1f), 1e-6)
        assertEquals(0.9, scallopRadius(PI / 9, 9, 0.1f), 1e-6)
        assertEquals(1.0, scallopRadius(2 * PI / 9, 9, 0.1f), 1e-6)
    }

    @Test
    fun `the outline stays inside the bounds`() {
        for (step in 0 until 360) {
            val r = scallopRadius(2 * PI * step / 360, 9, 0.1f)
            assert(r in 0.9 - 1e-6..1.0 + 1e-6)
        }
    }
}
