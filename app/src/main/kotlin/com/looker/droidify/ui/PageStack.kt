package com.looker.droidify.ui

import android.os.Bundle
import android.os.Parcelable
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.commit
import androidx.fragment.app.commitNow
import com.looker.droidify.utility.getParcelableArrayListCompat
import kotlinx.parcelize.Parcelize

/**
 * The screens of the activity: the tabs at the bottom and the pages opened over them.
 *
 * The tabs are added once and afterwards only hidden, so coming back to them reuses the same
 * fragment with its lists, scroll position and search. A page over the tabs is still rebuilt from
 * its saved state when it comes back, as before. The visited pages are saved with the activity
 * state, so Back keeps its meaning after a rotation or a return from the background.
 */
internal class PageStack(
    private val activity: FragmentActivity,
    private val containerId: Int,
    private val createHome: () -> Fragment,
    private val slideIn: Int,
    private val slideInKeep: Int,
    private val slideOut: Int,
) {
    @Parcelize
    class Record(
        val className: String,
        val arguments: Bundle?,
        val savedState: Fragment.SavedState?,
    ) : Parcelable

    private val records = mutableListOf<Record>()

    private val fragmentManager get() = activity.supportFragmentManager

    /** The tabs, kept in the fragment manager while a page covers them. */
    val home: Fragment?
        get() = fragmentManager.findFragmentByTag(HOME_TAG)

    /** The page over the tabs, null at the tabs themselves. */
    val page: Fragment?
        get() = fragmentManager.findFragmentByTag(PAGE_TAG)

    /** Whether Back moves to another screen of this activity instead of leaving the app. */
    val canGoBack: Boolean get() = records.isNotEmpty()

    /** The screen on top: the page over the tabs, or the tabs themselves. */
    val current: Fragment?
        get() {
            // A screen opened before the pending transaction ran would find nothing below it.
            fragmentManager.executePendingTransactions()
            return page ?: home
        }

    fun restoreFrom(state: Bundle?) {
        val records = state?.getParcelableArrayListCompat<Record>(STATE_RECORDS) ?: return
        this.records.clear()
        this.records += records
    }

    fun saveTo(outState: Bundle) {
        outState.putParcelableArrayList(STATE_RECORDS, ArrayList(records))
    }

    /** Adds the tabs. A restored activity already has them. */
    fun startHome() {
        fragmentManager.executePendingTransactions()
        if (home != null) return
        fragmentManager.commit {
            setReorderingAllowed(true)
            add(containerId, createHome(), HOME_TAG)
        }
    }

    /** Notification destinations have a single Back step to the existing tabs. */
    fun showOverHome(destination: Fragment) {
        fragmentManager.executePendingTransactions()
        val tabs = requireNotNull(home)
        val top = page
        records.clear()
        records += Record(tabs::class.java.name, tabs.arguments, null)
        if (top === destination) return
        fragmentManager.commitNow {
            setReorderingAllowed(true)
            top?.let { remove(it) }
            hide(tabs)
            add(containerId, destination, PAGE_TAG)
        }
    }

    /** Opens [fragment] over the screen on top, which keeps its state for the return. */
    fun push(fragment: Fragment) {
        fragmentManager.executePendingTransactions()
        val top = page ?: home
        val topIsPage = top != null && top === page
        top?.let {
            records += Record(
                className = it::class.java.name,
                arguments = it.arguments,
                // The tabs are kept and shown again, not rebuilt: saving their state here would
                // mark their child fragment manager as saved, and a bottom sheet shown from the
                // tabs (the home menu, the filters) would throw until they are resumed again.
                savedState = if (topIsPage) fragmentManager.saveFragmentInstanceState(it) else null,
            )
            it.view?.translationZ = Int.MIN_VALUE.toFloat()
        }
        fragmentManager.commit {
            setCustomAnimations(slideIn, slideInKeep)
            setReorderingAllowed(true)
            if (top != null) {
                if (topIsPage) remove(top) else hide(top)
            }
            add(containerId, fragment, PAGE_TAG)
        }
    }

    /** Closes the page on top. Returns false when there is nothing to close. */
    fun pop(): Boolean {
        fragmentManager.executePendingTransactions()
        if (records.isEmpty()) return false
        val record = records.removeAt(records.lastIndex)
        val top = page
        top?.view?.translationZ = Int.MAX_VALUE.toFloat()
        fragmentManager.commit {
            setCustomAnimations(0, slideOut)
            setReorderingAllowed(true)
            top?.let { remove(it) }
            if (records.isEmpty()) {
                val home = home
                if (home != null) show(home) else add(containerId, createHome(), HOME_TAG)
            } else {
                add(containerId, newInstanceOf(record), PAGE_TAG)
            }
        }
        return true
    }

    /** Closes every page and shows the tabs, for a shortcut or a deep link. */
    fun backToHome() {
        fragmentManager.executePendingTransactions()
        records.clear()
        val top = page
        top?.view?.translationZ = Int.MAX_VALUE.toFloat()
        fragmentManager.commit {
            setCustomAnimations(slideIn, slideOut)
            setReorderingAllowed(true)
            top?.let { remove(it) }
            val home = home
            if (home != null) show(home) else add(containerId, createHome(), HOME_TAG)
        }
    }

    /**
     * Reveals the tabs under the page on top, for the preview of a back gesture: the tabs are
     * shown without closing anything. Deeper stacks rebuild the page underneath only at the
     * close, so there is nothing to reveal over one page.
     */
    fun revealHomeForPreview() {
        if (records.size != 1) return
        fragmentManager.executePendingTransactions()
        val home = home ?: return
        if (!home.isHidden) return
        fragmentManager.commitNow { show(home) }
    }

    /** Hides the tabs again after a cancelled back-gesture preview. */
    fun concealHomeAfterCancelledPreview() {
        fragmentManager.executePendingTransactions()
        val home = home ?: return
        if (home.isHidden) return
        fragmentManager.commitNow { hide(home) }
    }

    private fun newInstanceOf(record: Record): Fragment {
        val fragment =
            Class.forName(record.className).getDeclaredConstructor().newInstance() as Fragment
        record.arguments?.let(fragment::setArguments)
        record.savedState?.let(fragment::setInitialSavedState)
        return fragment
    }

    companion object {
        private const val HOME_TAG = "home"
        private const val PAGE_TAG = "page"
        private const val STATE_RECORDS = "pageRecords"
    }
}
