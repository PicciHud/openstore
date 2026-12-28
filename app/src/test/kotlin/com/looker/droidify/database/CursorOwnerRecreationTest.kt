package com.looker.droidify.database

import android.database.Cursor
import android.os.Looper
import androidx.fragment.app.FragmentActivity
import androidx.loader.app.LoaderManager
import androidx.loader.content.Loader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.TimeUnit

/** A recreated owner reuses the retained loader and cursor instead of running the query again. */
@RunWith(RobolectricTestRunner::class)
class CursorOwnerRecreationTest {
    private val request = CursorOwner.Request.Repositories
    private lateinit var controller: ActivityController<FragmentActivity>

    @Test
    fun `reuses retained loader and cursor across recreation`() {
        initLegacyDatabase()
        controller = Robolectric.buildActivity(FragmentActivity::class.java).create()
        val firstOwner = CursorOwner()
        controller.get().supportFragmentManager.beginTransaction()
            .add(firstOwner, OWNER_TAG)
            .commitNow()
        controller.start().resume().visible()

        val first = attachAndAwait(firstOwner, RecordingCallback())
        firstOwner.detach(first.callback)

        controller.recreate()
        controller.get().supportFragmentManager.executePendingTransactions()

        val secondOwner = requireNotNull(
            controller.get().supportFragmentManager.findFragmentByTag(OWNER_TAG),
        ) as CursorOwner
        val loaderBeforeAttach = LoaderManager.getInstance(secondOwner).getLoader<Cursor>(request.id)
        assertSame(first.loader, loaderBeforeAttach)
        assertFalse(first.cursor.isClosed)

        val second = attachAndAwait(secondOwner, RecordingCallback())

        assertNotNull(first.loader)
        assertNotNull(second.loader)
        assertSame(first.loader, second.loader)
        assertSame(first.cursor, second.cursor)
        assertFalse(first.cursor.isClosed)
        assertEquals(1, first.callback.events.size)
        assertEquals(1, second.callback.events.size)
        assertSame(first.cursor, second.callback.events.single().second)
    }

    private fun attachAndAwait(owner: CursorOwner, callback: RecordingCallback): Snapshot {
        owner.attach(callback, request)
        val cursor = callback.awaitCursor()
        val loader = LoaderManager.getInstance(owner).getLoader<Cursor>(request.id)
        return Snapshot(loader, cursor, callback)
    }

    private class Snapshot(
        val loader: Loader<Cursor>?,
        val cursor: Cursor,
        val callback: RecordingCallback,
    )

    private class RecordingCallback : CursorOwner.Callback {
        val events = mutableListOf<Pair<CursorOwner.Request, Cursor?>>()

        override fun onCursorData(request: CursorOwner.Request, cursor: Cursor?) {
            events.add(request to cursor)
        }

        fun awaitCursor(): Cursor {
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
            while (System.nanoTime() < deadline) {
                shadowOf(Looper.getMainLooper()).idle()
                events.mapNotNull { it.second }.firstOrNull()?.let { return it }
                Thread.sleep(10)
            }
            shadowOf(Looper.getMainLooper()).idle()
            return events.mapNotNull { it.second }.firstOrNull()
                ?: throw AssertionError("No cursor delivered")
        }
    }

    private companion object {
        const val OWNER_TAG = "cursor-owner-recreation-test"
    }
}
