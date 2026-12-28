package com.looker.droidify.ui.appList

import android.content.Context
import android.graphics.Color
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.R
import com.looker.droidify.databinding.ExploreHeaderBinding
import com.looker.droidify.databinding.NewAppsColumnBinding
import com.looker.droidify.widget.CatalogColor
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
            val tones = tileTones(CatalogColor(color))
            assertEquals(ColorUtils.blendARGB(color, Color.WHITE, 0.75f), tones.light)
            assertEquals(ColorUtils.blendARGB(color, Color.BLACK, 0.75f), tones.dark)
            assertTrue(ColorUtils.calculateContrast(tones.dark, tones.light) >= 4.5)
            assertTrue(ColorUtils.calculateContrast(tones.light, tones.dark) >= 4.5)
        }
    }

    @Test
    fun `muted fields keep their tint and readable text in both themes`() {
        val field = Color.rgb(171, 190, 188)
        val tones = tileTones(CatalogColor(field, mutedField = true))
        assertEquals(Color.rgb(217, 225, 224), tones.light)
        assertEquals(Color.rgb(42, 47, 47), tones.dark)
        for (color in listOf(field, Color.rgb(57, 96, 70), Color.rgb(255, 230, 245))) {
            val pair = tileTones(CatalogColor(color, mutedField = true))
            assertTrue(ColorUtils.calculateContrast(pair.dark, pair.light) >= 4.5)
            assertTrue(ColorUtils.calculateContrast(pair.light, pair.dark) >= 4.5)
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
        // The full list opens from the arrow at the end of the pages, not from the heading.
        val labels = texts(header.heading.root)
        assertTrue(labels.none { it == context.getString(R.string.see_all) })
        assertTrue(column.topTile.root.isFocusable)
        assertTrue(column.bottomTile.root.isFocusable)
    }

    /** Every text the user can read in a view tree, the heading's label included. */
    private fun texts(view: View): List<String> = buildList {
        if (view is TextView && view.text.isNotEmpty()) add(view.text.toString())
        if (view is ViewGroup) for (index in 0 until view.childCount) addAll(texts(view.getChildAt(index)))
    }
}
