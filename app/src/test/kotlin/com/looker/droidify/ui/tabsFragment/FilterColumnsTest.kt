package com.looker.droidify.ui.tabsFragment

import org.junit.Assert.assertEquals
import org.junit.Test

/** Columns of the choices in the filter sheet. */
class FilterColumnsTest {

    @Test
    fun `two columns on a phone, more in landscape up to the width of the sheet`() {
        assertEquals(2, filterColumns(screenWidthDp = 360, fontScale = 1f))
        assertEquals(2, filterColumns(screenWidthDp = 412, fontScale = 1.3f))
        assertEquals(3, filterColumns(screenWidthDp = 800, fontScale = 1f))
        assertEquals(3, filterColumns(screenWidthDp = 1200, fontScale = 1f))
    }

    @Test
    fun `one column when large text would not fit in two`() {
        assertEquals(1, filterColumns(screenWidthDp = 320, fontScale = 1f))
        assertEquals(1, filterColumns(screenWidthDp = 360, fontScale = 1.5f))
        assertEquals(1, filterColumns(screenWidthDp = 412, fontScale = 2f))
        assertEquals(1, filterColumns(screenWidthDp = 100, fontScale = 1f))
    }
}
