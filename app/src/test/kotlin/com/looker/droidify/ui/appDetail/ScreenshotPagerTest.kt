package com.looker.droidify.ui.appDetail

import android.content.Context
import android.view.View
import android.view.View.MeasureSpec
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "mdpi")
class ScreenshotPagerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val snap = ScreenshotPageSnapHelper()

    private fun gallery(
        space: Int,
        count: Int,
        direction: Int,
        ratio: (Int) -> Float = { 0f },
    ): RecyclerView {
        val list = RecyclerView(context)
        list.layoutDirection = direction
        list.clipToPadding = false
        list.setPadding(12, 24, 12, 8)
        list.layoutManager = ScreenshotPageLayoutManager(context, ratio)
        list.adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            override fun getItemCount() = count

            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                val cell = View(parent.context)
                cell.layoutParams = RecyclerView.LayoutParams(1, 1).apply {
                    marginStart = 4
                    marginEnd = 4
                }
                return object : RecyclerView.ViewHolder(cell) {}
            }

            override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) = Unit
        }
        list.measure(
            MeasureSpec.makeMeasureSpec(space + 24, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(300, MeasureSpec.EXACTLY),
        )
        list.layout(0, 0, list.measuredWidth, list.measuredHeight)
        return list
    }

    @Test
    fun `mixed previews keep their height spacing and final edge in both directions`() {
        val ratios = listOf(0.5f, 1.5f, 1f)
        for (direction in listOf(View.LAYOUT_DIRECTION_LTR, View.LAYOUT_DIRECTION_RTL)) {
            val list = gallery(390, ratios.size, direction) { ratios[it] }
            val manager = list.layoutManager as ScreenshotPageLayoutManager
            val portrait = requireNotNull(manager.findViewByPosition(0))
            val landscape = requireNotNull(manager.findViewByPosition(1))
            assertEquals(portrait.height, landscape.height)
            assertEquals((portrait.height * ratios[0]).roundToInt(), portrait.width)
            assertEquals((landscape.height * ratios[1]).roundToInt(), landscape.width)
            val gap = maxOf(portrait.left, landscape.left) - minOf(portrait.right, landscape.right)
            assertEquals(8, gap)
            val forward = if (direction == View.LAYOUT_DIRECTION_RTL) -1 else 1
            assertEquals(1, snap.findTargetSnapPosition(manager, forward * 1000, 0))
            list.scrollBy(forward * 1000, 0)
            val square = requireNotNull(manager.findViewByPosition(2))
            assertEquals(square.height, square.width)
            assertEquals(landscape.height, square.height)
            val target = requireNotNull(snap.findSnapView(manager))
            assertEquals(0, snap.calculateDistanceToFinalSnap(manager, target)[0])
            assertEquals(2, manager.findLastCompletelyVisibleItemPosition())
        }
    }

    @Test
    fun `a late wide preview can pan to either edge without snapping back`() {
        var ratio = 0f
        val list = gallery(320, 1, View.LAYOUT_DIRECTION_LTR) { ratio }
        val manager = list.layoutManager as ScreenshotPageLayoutManager
        val cell = requireNotNull(manager.findViewByPosition(0))
        val height = cell.height
        ratio = 2f
        cell.requestLayout()
        list.measure(
            MeasureSpec.makeMeasureSpec(list.width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(list.height, MeasureSpec.EXACTLY),
        )
        list.layout(0, 0, list.width, list.height)
        assertEquals(height, cell.height)
        assertEquals(2 * height, cell.width)
        list.scrollBy(1000, 0)
        assertEquals(list.width - list.paddingRight - 4, cell.right)
        assertTrue(snap.findSnapView(manager) == null)
        list.scrollBy(-1000, 0)
        assertEquals(list.paddingLeft + 4, cell.left)
    }

    @Test
    fun `dragging past halfway with four images and three slots settles on the last image`() {
        val list = gallery(390, 4, View.LAYOUT_DIRECTION_LTR)
        val manager = requireNotNull(list.layoutManager)
        list.scrollBy(90, 0)
        val target = requireNotNull(snap.findSnapView(manager))
        assertEquals(1, manager.getPosition(target))
        assertEquals(40, snap.calculateDistanceToFinalSnap(manager, target)[0])
    }

    @Test
    fun `full and partial last pages stay put in both directions including rounding pixels`() {
        for ((space, slots) in listOf(321 to 2, 390 to 3, 392 to 3, 643 to 4)) {
            for (extra in 1..slots) {
                for (direction in listOf(View.LAYOUT_DIRECTION_LTR, View.LAYOUT_DIRECTION_RTL)) {
                    val list = gallery(space, slots + extra, direction)
                    val manager = list.layoutManager as ScreenshotPageLayoutManager
                    val forward = if (direction == View.LAYOUT_DIRECTION_RTL) -1 else 1
                    assertEquals(slots, manager.perPage)
                    assertEquals(extra, snap.findTargetSnapPosition(manager, forward * 1000, 0))
                    list.scrollBy(forward * space, 0)
                    assertTrue(manager.findLastCompletelyVisibleItemPosition() == slots + extra - 1)
                    val target = requireNotNull(snap.findSnapView(manager))
                    assertEquals(extra, manager.getPosition(target))
                    assertEquals(0, snap.calculateDistanceToFinalSnap(manager, target)[0])
                    assertEquals(0, snap.findTargetSnapPosition(manager, -forward * 1000, 0))
                }
            }
        }
    }

    @Test
    fun `an incomplete third page returns to the second page`() {
        val list = gallery(390, 7, View.LAYOUT_DIRECTION_LTR)
        val manager = requireNotNull(list.layoutManager)
        assertEquals(3, snap.findTargetSnapPosition(manager, 1000, 0))
        list.scrollBy(390, 0)
        assertEquals(4, snap.findTargetSnapPosition(manager, 1000, 0))
        list.scrollBy(130, 0)
        assertEquals(3, snap.findTargetSnapPosition(manager, -1000, 0))
    }
}
