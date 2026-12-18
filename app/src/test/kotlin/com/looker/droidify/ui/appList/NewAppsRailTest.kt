package com.looker.droidify.ui.appList

import android.content.Context
import android.graphics.Color
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import androidx.core.graphics.ColorUtils
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.R
import com.looker.droidify.databinding.ExploreHeaderBinding
import com.looker.droidify.databinding.NewAppsColumnBinding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NewAppsRailTest {
    @Test
    fun `tile tones meet AA on light and dark backgrounds`() {
        for (color in listOf(Color.WHITE, Color.BLACK, Color.GRAY, Color.YELLOW, Color.RED, Color.BLUE)) {
            val tones = tileTones(color)
            assertTrue(ColorUtils.calculateContrast(tones.dark, tones.light) >= 4.5)
            assertTrue(ColorUtils.calculateContrast(tones.light, tones.dark) >= 4.5)
        }
    }

    @Test
    fun `the header and both tiles inflate with independent actions`() {
        val context = ContextThemeWrapper(
            ApplicationProvider.getApplicationContext<Context>(),
            R.style.Theme_Main_Light,
        )
        val inflater = LayoutInflater.from(context)
        val header = ExploreHeaderBinding.inflate(inflater)
        // NewAppsRail normally installs this before the adapter inflates a column.
        header.pages.layoutManager = LinearLayoutManager(context, RecyclerView.HORIZONTAL, false)
        val column = NewAppsColumnBinding.inflate(inflater, header.pages, false)
        assertEquals(context.getString(R.string.see_all), header.heading.seeAll.text)
        assertTrue(column.topTile.root.isFocusable)
        assertTrue(column.bottomTile.root.isFocusable)
    }
}
