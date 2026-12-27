package com.looker.droidify.ui

import android.os.Bundle
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import com.looker.droidify.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController

/** A screen over the tabs. The platform rebuilds it from its saved state. */
class PageStackTestPage : Fragment()

/** The tabs. They are added once and then kept. */
class PageStackTestHome : Fragment()

/**
 * The screens of the activity must behave as before: Back returns to the tabs, the visited pages
 * survive a restart, a shortcut closes them all. The tabs themselves are no longer built again on
 * the way back, which is what these tests hold down.
 */
@RunWith(RobolectricTestRunner::class)
class PageStackTest {

    private lateinit var controller: ActivityController<FragmentActivity>
    private lateinit var activity: FragmentActivity
    private var homesBuilt = 0

    @Before
    fun setUp() {
        controller = Robolectric.buildActivity(FragmentActivity::class.java)
        controller.create()
        activity = controller.get()
        // The activity adds its container after the super call, as MainActivity does.
        activity.addContentView(
            FrameLayout(activity).apply { id = R.id.main_content },
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        controller.start().resume().visible()
    }

    @Test
    fun `install notifications replace details and Back returns directly to the same tabs`() {
        val pages = stack()
        pages.startHome()
        val home = requireNotNull(pages.current)
        pages.push(PageStackTestPage())
        pages.push(PageStackTestPage())
        pages.showOverHome(PageStackTestPage())
        val second = PageStackTestPage()
        pages.showOverHome(second)
        pages.showOverHome(second)
        assertSame(second, pages.current)
        assertTrue(second.isResumed)
        assertTrue(pages.pop())
        assertSame(home, pages.current)
        assertFalse(pages.canGoBack)
        assertFalse(home.isHidden)
        assertEquals(1, homesBuilt)
    }

    @Test
    fun `the first page hides the tabs instead of replacing them`() {
        val pages = stack()
        pages.startHome()
        flush()
        val home = requireNotNull(pages.home)
        assertEquals(1, homesBuilt)

        pages.push(PageStackTestPage())
        flush()

        assertSame(home, pages.home)
        assertTrue(home.isHidden)
        assertTrue(home.isAdded)
        assertTrue(pages.page is PageStackTestPage)
        assertTrue(pages.page?.isAdded == true)
        assertSame(pages.page, pages.current)
        assertTrue(pages.canGoBack)
        assertEquals(1, homesBuilt)
    }

    @Test
    fun `back returns to the same tabs`() {
        val pages = stack()
        pages.startHome()
        flush()
        val home = requireNotNull(pages.home)
        pages.push(PageStackTestPage())
        flush()

        assertTrue(pages.pop())
        flush()

        assertSame(home, pages.home)
        assertFalse(home.isHidden)
        assertTrue(home.isAdded)
        assertNull(pages.page)
        assertSame(home, pages.current)
        assertFalse(pages.canGoBack)
        assertEquals(1, homesBuilt)
    }

    @Test
    fun `a page under another one is rebuilt, as before`() {
        val pages = stack()
        pages.startHome()
        flush()
        val home = requireNotNull(pages.home)
        pages.push(PageStackTestPage())
        flush()
        val first = requireNotNull(pages.page)
        pages.push(PageStackTestPage())
        flush()
        assertNotSame(first, pages.page)

        assertTrue(pages.pop())
        flush()

        val middle = pages.page
        assertNotNull(middle)
        assertNotSame(first, middle)
        assertTrue(middle is PageStackTestPage)
        assertSame(home, pages.home)
        assertTrue(pages.canGoBack)

        assertTrue(pages.pop())
        flush()

        assertSame(home, pages.home)
        assertFalse(home.isHidden)
        assertFalse(pages.canGoBack)
        assertEquals(1, homesBuilt)
    }

    @Test
    fun `a shortcut closes every page and shows the tabs`() {
        val pages = stack()
        pages.startHome()
        flush()
        val home = requireNotNull(pages.home)
        pages.push(PageStackTestPage())
        flush()
        pages.push(PageStackTestPage())
        flush()

        pages.backToHome()
        flush()

        assertFalse(pages.canGoBack)
        assertNull(pages.page)
        assertSame(home, pages.home)
        assertFalse(home.isHidden)
        assertSame(home, pages.current)
        assertEquals(1, homesBuilt)
    }

    @Test
    fun `at the tabs there is nothing to close`() {
        val pages = stack()
        pages.startHome()
        flush()

        assertFalse(pages.pop())
        assertFalse(pages.canGoBack)
        assertFalse(requireNotNull(pages.home).isHidden)
    }

    @Test
    fun `opening a page does not mark the tabs as saved`() {
        val pages = stack()
        pages.startHome()
        flush()
        val home = requireNotNull(pages.home)

        pages.push(PageStackTestPage())
        flush()
        // A bottom sheet of the tabs (the home menu, the filters) is shown through this manager
        // and throws when it holds saved state.
        assertFalse(home.childFragmentManager.isStateSaved)

        assertTrue(pages.pop())
        flush()
        assertFalse(home.childFragmentManager.isStateSaved)
    }

    @Test
    fun `the visited pages are saved with the activity state`() {
        val pages = stack()
        pages.startHome()
        flush()
        pages.push(PageStackTestPage())
        flush()

        val state = Bundle()
        pages.saveTo(state)
        val restored = stack().apply { restoreFrom(state) }
        val nothing = stack().apply { restoreFrom(null) }

        assertTrue(restored.canGoBack)
        assertFalse(nothing.canGoBack)
    }

    @Test
    fun `a restart restores the tabs with the page over them`() {
        val pages = stack()
        pages.startHome()
        flush()
        pages.push(PageStackTestPage())
        flush()

        val state = Bundle()
        controller.pause()
        controller.saveInstanceState(state)
        pages.saveTo(state)
        controller.stop()
        controller.destroy()

        val restarted = Robolectric.buildActivity(FragmentActivity::class.java)
        restarted.create(state)
        val restartedActivity = restarted.get()
        restartedActivity.addContentView(
            FrameLayout(restartedActivity).apply { id = R.id.main_content },
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        restarted.start().resume().visible()
        restartedActivity.supportFragmentManager.executePendingTransactions()

        val restored = stack(restartedActivity).apply { restoreFrom(state) }
        val home = restored.home
        val page = restored.page

        assertNotNull(home)
        assertNotNull(page)
        assertTrue(requireNotNull(home).isHidden)
        assertFalse(requireNotNull(page).isHidden)
        assertTrue(restored.canGoBack)
        assertSame(page, restored.current)
        // The tabs come back with the state of the screen: they are not built again.
        assertEquals(1, homesBuilt)

        assertTrue(restored.pop())
        restartedActivity.supportFragmentManager.executePendingTransactions()
        assertSame(home, restored.home)
        assertFalse(requireNotNull(home).isHidden)
        assertFalse(restored.canGoBack)
    }

    @Test
    fun `a back-gesture preview reveals the tabs and a cancel hides them again`() {
        val pages = stack()
        pages.startHome()
        flush()
        val home = requireNotNull(pages.home)
        pages.push(PageStackTestPage())
        flush()
        assertTrue(home.isHidden)

        pages.revealHomeForPreview()
        flush()

        assertFalse(home.isHidden)
        assertTrue(home.isAdded)
        assertTrue(pages.page is PageStackTestPage)
        assertTrue(pages.canGoBack)

        pages.concealHomeAfterCancelledPreview()
        flush()

        assertTrue(home.isHidden)
        assertTrue(pages.page is PageStackTestPage)
        assertTrue(pages.canGoBack)
    }

    @Test
    fun `a back-gesture preview does not reveal the tabs under two pages`() {
        val pages = stack()
        pages.startHome()
        flush()
        val home = requireNotNull(pages.home)
        pages.push(PageStackTestPage())
        flush()
        pages.push(PageStackTestPage())
        flush()
        assertTrue(home.isHidden)

        pages.revealHomeForPreview()
        flush()

        assertTrue(home.isHidden)
        assertTrue(pages.canGoBack)
    }

    private fun stack(host: FragmentActivity = activity): PageStack = PageStack(
        activity = host,
        containerId = R.id.main_content,
        createHome = {
            homesBuilt++
            PageStackTestHome()
        },
        slideIn = 0,
        slideInKeep = 0,
        slideOut = 0,
    )

    private fun flush() = activity.supportFragmentManager.executePendingTransactions()
}
