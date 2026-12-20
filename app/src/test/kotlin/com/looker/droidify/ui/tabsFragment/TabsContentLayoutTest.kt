package com.looker.droidify.ui.tabsFragment

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.View.MeasureSpec
import android.view.ViewGroup
import androidx.test.core.app.ApplicationProvider
import com.google.android.material.navigation.NavigationBarView
import com.google.android.material.navigationrail.NavigationRailView
import com.looker.droidify.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The area of the lists must always be measured with its real size. A measure pass without a
 * height lays the lists out with no height: they drop their rows, which cancels the touch in
 * progress, and start again from the first one.
 */
@RunWith(RobolectricTestRunner::class)
class TabsContentLayoutTest {

    @Test
    @Config(qualifiers = "w411dp-h891dp-port")
    fun `lists have a fixed size in every measure pass in portrait`() {
        assertListsHaveFixedSize(rail = false)
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land")
    fun `lists have a fixed size in every measure pass in landscape`() {
        assertListsHaveFixedSize(rail = true)
    }

    private fun assertListsHaveFixedSize(rail: Boolean) {
        val context = ContextThemeWrapper(
            ApplicationProvider.getApplicationContext<Context>(),
            R.style.Theme_Main_Light,
        )
        val root = LayoutInflater.from(context).inflate(R.layout.tabs_content, null)
        val navigation = root.findViewById<NavigationBarView>(R.id.bottom_navigation)
        assertEquals("navigation rail", rail, navigation is NavigationRailView)

        val lists = MeasureRecorder(context)
        root.findViewById<ViewGroup>(R.id.page_content).addView(
            lists,
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        root.measure(
            MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
        )

        assertEquals("measure modes", setOf("EXACTLY"), lists.modes)
    }

    /**
     * The same space above and below the items keeps the icons and the labels where Material
     * puts them: the bar grows by the padding of both sides. The height on screen is checked on
     * the device, because Material measures the items from their fonts.
     */
    @Test
    @Config(qualifiers = "w411dp-h891dp-port")
    fun `the bottom bar pads its items equally above and below`() {
        val context = ContextThemeWrapper(
            ApplicationProvider.getApplicationContext<Context>(),
            R.style.Theme_Main_Light,
        )
        val root = LayoutInflater.from(context).inflate(R.layout.tabs_content, null)
        val bar = root.findViewById<NavigationBarView>(R.id.bottom_navigation)
        root.measure(
            MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
        )

        assertTrue("padding above the items", bar.paddingTop > 0)
        assertEquals("padding above and below", bar.paddingTop, bar.paddingBottom)
    }

    private class MeasureRecorder(context: Context) : View(context) {
        val modes = mutableSetOf<String>()

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            modes += modeName(widthMeasureSpec)
            modes += modeName(heightMeasureSpec)
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        }

        private fun modeName(measureSpec: Int): String = when (MeasureSpec.getMode(measureSpec)) {
            MeasureSpec.EXACTLY -> "EXACTLY"
            MeasureSpec.AT_MOST -> "AT_MOST"
            else -> "UNSPECIFIED"
        }
    }

    private companion object {
        const val WIDTH = 1200
        const val HEIGHT = 1000
    }
}
